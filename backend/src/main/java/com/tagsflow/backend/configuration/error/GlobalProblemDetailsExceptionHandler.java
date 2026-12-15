package com.tagsflow.backend.configuration.error;

import com.tagsflow.backend.shared.diagnostics.SensitiveDataRedactor;
import com.tagsflow.backend.shared.error.ApiErrorCode;
import com.tagsflow.backend.shared.error.FieldViolation;
import com.tagsflow.backend.shared.error.TagsflowException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Path;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.validation.method.ParameterValidationResult;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Global HTTP exception handler ({@link RestControllerAdvice}) that converts domain, validation,
 * HTTP protocol, persistence, and unexpected errors into RFC 9457 Problem Details without leaking stack traces or secrets.
 */
@RestControllerAdvice
public class GlobalProblemDetailsExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalProblemDetailsExceptionHandler.class);

    private static final String VALIDATION_FAILED_DETAIL = "Request validation failed.";
    private static final String MALFORMED_REQUEST_DETAIL = "Request body is missing or malformed.";
    private static final String METHOD_NOT_ALLOWED_DETAIL = "HTTP method is not supported for this endpoint.";
    private static final String UNSUPPORTED_MEDIA_TYPE_DETAIL = "Media type is not supported for this endpoint.";
    private static final String RESOURCE_NOT_FOUND_DETAIL = "The requested resource was not found.";
    private static final String INTERNAL_ERROR_DETAIL = "An unexpected internal error occurred.";

    private static final String INVALID_VALUE_MESSAGE = "Invalid value.";
    private static final String INVALID_PARAMETER_FORMAT_MESSAGE = "Invalid parameter format.";
    private static final String MISSING_PARAMETER_MESSAGE = "Required parameter is missing.";
    private static final String MISSING_HEADER_MESSAGE = "Required header is missing.";

    private static final String DEFAULT_PARAMETER_FIELD = "parameter";
    private static final String DEFAULT_HEADER_FIELD = "header";
    private static final String DEFAULT_REQUEST_FIELD = "request";

    private static final String CODE_TYPE_MISMATCH = "TypeMismatch";
    private static final String CODE_MISSING_PARAMETER = "MissingParameter";
    private static final String CODE_MISSING_HEADER = "MissingHeader";
    private static final String CAUSE_TYPE_NONE = "none";

    private final ProblemDetailFactory problemDetailFactory;

    public GlobalProblemDetailsExceptionHandler(ProblemDetailFactory problemDetailFactory) {
        this.problemDetailFactory = problemDetailFactory;
    }

    /** Converts controlled {@link TagsflowException} errors into their HTTP status and logs the event with {@code correlationId}. */
    @ExceptionHandler(TagsflowException.class)
    public ResponseEntity<ProblemDetail> handleTagsflowException(
        TagsflowException ex,
        HttpServletRequest request
    ) {
        String correlationId = problemDetailFactory.resolveCorrelationId(request);
        ApiErrorCode errorCode = ex.getErrorCode();
        String redactedDetail = SensitiveDataRedactor.redact(ex.getSafeDetail());
        if (errorCode.httpStatus() >= 500) {
            String causeType = ex.getCause() == null ? CAUSE_TYPE_NONE : ex.getCause().getClass().getSimpleName();
            log.error(
                "Backend problem response correlationId={} errorCode={} causeType={} detail={}",
                correlationId,
                errorCode.name(),
                causeType,
                redactedDetail
            );
        } else {
            log.warn(
                "Client problem response correlationId={} errorCode={}",
                correlationId,
                errorCode.name()
            );
        }
        return problemDetailFactory.create(errorCode, ex.getSafeDetail(), ex.getFieldErrors(), request);
    }

    /** Converts {@code @Valid} request body validation failures into 400 {@code VALIDATION_ERROR} with {@code fieldErrors}. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemDetail> handleMethodArgumentNotValid(
        MethodArgumentNotValidException ex,
        HttpServletRequest request
    ) {
        List<FieldViolation> violations = new ArrayList<>();
        for (FieldError fieldError : ex.getBindingResult().getFieldErrors()) {
            violations.add(new FieldViolation(
                nonBlankOrDefault(fieldError.getField(), DEFAULT_REQUEST_FIELD),
                safeValidationMessage(fieldError.getDefaultMessage()),
                fieldError.getCode()
            ));
        }
        for (ObjectError objectError : ex.getBindingResult().getGlobalErrors()) {
            violations.add(new FieldViolation(
                nonBlankOrDefault(objectError.getObjectName(), DEFAULT_REQUEST_FIELD),
                safeValidationMessage(objectError.getDefaultMessage()),
                objectError.getCode()
            ));
        }
        return problemDetailFactory.create(
            ApiErrorCode.VALIDATION_ERROR,
            VALIDATION_FAILED_DETAIL,
            violations,
            request
        );
    }

    /** Converts controller method parameter validation failures into 400 {@code VALIDATION_ERROR}. */
    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ProblemDetail> handleHandlerMethodValidation(
        HandlerMethodValidationException ex,
        HttpServletRequest request
    ) {
        List<FieldViolation> violations = new ArrayList<>();
        for (ParameterValidationResult result : ex.getParameterValidationResults()) {
            String fieldName = nonBlankOrDefault(
                result.getMethodParameter().getParameterName(),
                DEFAULT_PARAMETER_FIELD
            );
            for (MessageSourceResolvable error : result.getResolvableErrors()) {
                String resolvedField = (error instanceof FieldError fieldError)
                    ? nonBlankOrDefault(fieldError.getField(), fieldName)
                    : fieldName;
                violations.add(new FieldViolation(
                    resolvedField,
                    safeValidationMessage(error.getDefaultMessage()),
                    extractFirstCode(error)
                ));
            }
        }
        return problemDetailFactory.create(
            ApiErrorCode.VALIDATION_ERROR,
            VALIDATION_FAILED_DETAIL,
            violations,
            request
        );
    }

    /** Converts Jakarta {@link ConstraintViolationException} errors into 400 {@code VALIDATION_ERROR} without echoing rejected values. */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ProblemDetail> handleConstraintViolation(
        ConstraintViolationException ex,
        HttpServletRequest request
    ) {
        List<FieldViolation> violations = ex.getConstraintViolations().stream()
            .map(GlobalProblemDetailsExceptionHandler::toFieldViolation)
            .toList();
        return problemDetailFactory.create(
            ApiErrorCode.VALIDATION_ERROR,
            VALIDATION_FAILED_DETAIL,
            violations,
            request
        );
    }

    /** Converts parameter type conversion errors (such as invalid UUIDs or enums) into 400 {@code VALIDATION_ERROR}. */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ProblemDetail> handleTypeMismatch(
        MethodArgumentTypeMismatchException ex,
        HttpServletRequest request
    ) {
        FieldViolation violation = new FieldViolation(
            nonBlankOrDefault(ex.getName(), DEFAULT_PARAMETER_FIELD),
            INVALID_PARAMETER_FORMAT_MESSAGE,
            CODE_TYPE_MISMATCH
        );
        return problemDetailFactory.create(
            ApiErrorCode.VALIDATION_ERROR,
            VALIDATION_FAILED_DETAIL,
            List.of(violation),
            request
        );
    }

    /** Converts missing required query parameters into 400 {@code VALIDATION_ERROR}. */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ProblemDetail> handleMissingServletRequestParameter(
        MissingServletRequestParameterException ex,
        HttpServletRequest request
    ) {
        FieldViolation violation = new FieldViolation(
            nonBlankOrDefault(ex.getParameterName(), DEFAULT_PARAMETER_FIELD),
            MISSING_PARAMETER_MESSAGE,
            CODE_MISSING_PARAMETER
        );
        return problemDetailFactory.create(
            ApiErrorCode.VALIDATION_ERROR,
            VALIDATION_FAILED_DETAIL,
            List.of(violation),
            request
        );
    }

    /** Converts missing required HTTP headers into 400 {@code VALIDATION_ERROR}. */
    @ExceptionHandler(MissingRequestHeaderException.class)
    public ResponseEntity<ProblemDetail> handleMissingRequestHeader(
        MissingRequestHeaderException ex,
        HttpServletRequest request
    ) {
        FieldViolation violation = new FieldViolation(
            nonBlankOrDefault(ex.getHeaderName(), DEFAULT_HEADER_FIELD),
            MISSING_HEADER_MESSAGE,
            CODE_MISSING_HEADER
        );
        return problemDetailFactory.create(
            ApiErrorCode.VALIDATION_ERROR,
            VALIDATION_FAILED_DETAIL,
            List.of(violation),
            request
        );
    }

    /** Converts malformed or unreadable JSON bodies into 400 {@code MALFORMED_REQUEST} with a fixed safe message. */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ProblemDetail> handleHttpMessageNotReadable(
        HttpMessageNotReadableException ex,
        HttpServletRequest request
    ) {
        String correlationId = problemDetailFactory.resolveCorrelationId(request);
        log.warn("Malformed request payload correlationId={}", correlationId);
        return problemDetailFactory.create(
            ApiErrorCode.MALFORMED_REQUEST,
            MALFORMED_REQUEST_DETAIL,
            request
        );
    }

    /** Converts unsupported HTTP methods into 405 {@code METHOD_NOT_ALLOWED} and sets the RFC 9110 {@code Allow} header. */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ProblemDetail> handleMethodNotSupported(
        HttpRequestMethodNotSupportedException ex,
        HttpServletRequest request
    ) {
        ResponseEntity<ProblemDetail> response = problemDetailFactory.create(
            ApiErrorCode.METHOD_NOT_ALLOWED,
            METHOD_NOT_ALLOWED_DETAIL,
            request
        );
        Set<HttpMethod> supportedMethods = ex.getSupportedHttpMethods();
        if (supportedMethods == null || supportedMethods.isEmpty()) {
            return response;
        }
        HttpHeaders headers = new HttpHeaders();
        headers.putAll(response.getHeaders());
        headers.setAllow(supportedMethods);
        return new ResponseEntity<>(response.getBody(), headers, response.getStatusCode());
    }

    /** Converts unsupported request content types into 415 {@code UNSUPPORTED_MEDIA_TYPE}. */
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ProblemDetail> handleMediaTypeNotSupported(
        HttpMediaTypeNotSupportedException ex,
        HttpServletRequest request
    ) {
        return problemDetailFactory.create(
            ApiErrorCode.UNSUPPORTED_MEDIA_TYPE,
            UNSUPPORTED_MEDIA_TYPE_DETAIL,
            request
        );
    }

    /** Converts unknown routes into 404 {@code RESOURCE_NOT_FOUND} using RFC 9457 Problem Details. */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ProblemDetail> handleNoResourceFound(
        NoResourceFoundException ex,
        HttpServletRequest request
    ) {
        return problemDetailFactory.create(
            ApiErrorCode.RESOURCE_NOT_FOUND,
            RESOURCE_NOT_FOUND_DETAIL,
            request
        );
    }

    /** Converts database access errors into 500 {@code INTERNAL_SERVER_ERROR} without exposing SQL, constraints, or stack traces. */
    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<ProblemDetail> handleDataAccessException(
        DataAccessException ex,
        HttpServletRequest request
    ) {
        String correlationId = problemDetailFactory.resolveCorrelationId(request);
        log.error(
            "Persistence failure correlationId={} exceptionType={} message={}",
            correlationId,
            ex.getClass().getSimpleName(),
            SensitiveDataRedactor.redact(ex.getMessage())
        );
        return problemDetailFactory.create(
            ApiErrorCode.INTERNAL_SERVER_ERROR,
            INTERNAL_ERROR_DETAIL,
            request
        );
    }

    /** Catches any unhandled exception, returning a generic 500 {@code INTERNAL_SERVER_ERROR} and logging a redacted summary. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> handleUnexpectedException(
        Exception ex,
        HttpServletRequest request
    ) {
        String correlationId = problemDetailFactory.resolveCorrelationId(request);
        log.error(
            "Unexpected server failure correlationId={} exceptionType={} message={}",
            correlationId,
            ex.getClass().getSimpleName(),
            SensitiveDataRedactor.redact(ex.getMessage())
        );
        return problemDetailFactory.create(
            ApiErrorCode.INTERNAL_SERVER_ERROR,
            INTERNAL_ERROR_DETAIL,
            request
        );
    }

    /** Converts a Jakarta {@link ConstraintViolation} into a safe {@link FieldViolation}. */
    private static FieldViolation toFieldViolation(ConstraintViolation<?> violation) {
        String field = extractLeafProperty(violation.getPropertyPath());
        String code = null;
        if (violation.getConstraintDescriptor() != null
            && violation.getConstraintDescriptor().getAnnotation() != null) {
            code = violation.getConstraintDescriptor().getAnnotation().annotationType().getSimpleName();
        }
        return new FieldViolation(field, safeValidationMessage(violation.getMessage()), code);
    }

    /** Extracts the leaf field name from a validation {@link Path}. */
    private static String extractLeafProperty(Path propertyPath) {
        if (propertyPath == null) {
            return DEFAULT_REQUEST_FIELD;
        }
        String leaf = null;
        for (Path.Node node : propertyPath) {
            if (node.getName() != null && !node.getName().isBlank()) {
                leaf = node.getName();
            }
        }
        return nonBlankOrDefault(leaf, DEFAULT_REQUEST_FIELD);
    }

    /** Extracts the shortest constraint code from a {@link MessageSourceResolvable}. */
    private static String extractFirstCode(MessageSourceResolvable resolvable) {
        String[] codes = resolvable.getCodes();
        if (codes == null || codes.length == 0) {
            return null;
        }
        return codes[codes.length - 1];
    }

    /** Redacts a validation message with {@link SensitiveDataRedactor}, falling back to a safe default text if blank. */
    private static String safeValidationMessage(String message) {
        if (message == null || message.isBlank()) {
            return INVALID_VALUE_MESSAGE;
        }
        String redacted = SensitiveDataRedactor.redact(message);
        return (redacted == null || redacted.isBlank()) ? INVALID_VALUE_MESSAGE : redacted;
    }

    /** Returns {@code value} when non-blank, or {@code fallback} otherwise. */
    private static String nonBlankOrDefault(String value, String fallback) {
        return (value == null || value.isBlank()) ? fallback : value;
    }
}
