package com.tagsflow.backend.configuration.error;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.tagsflow.backend.shared.diagnostics.CorrelationContext;
import com.tagsflow.backend.shared.diagnostics.SensitiveDataRedactor;
import com.tagsflow.backend.shared.error.ApiErrorCode;
import com.tagsflow.backend.shared.error.FieldViolation;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.MDC;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Central factory for building RFC 9457 ({@code application/problem+json}) HTTP error responses,
 * ensuring {@code correlationId}, zero-leak sanitization of {@code detail}/{@code instance}, and no rejected values.
 */
@Component
public class ProblemDetailFactory {

    private static final String CODE_PROPERTY = "code";
    private static final String CORRELATION_ID_PROPERTY = "correlationId";
    private static final String FIELD_ERRORS_PROPERTY = "fieldErrors";
    private static final String FALLBACK_FIELD_MESSAGE = "Invalid value.";
    private static final Pattern MATRIX_PARAM_PATTERN = Pattern.compile(";[^/]*+");

    /**
     * Builds an RFC 9457 response without a {@code fieldErrors} list.
     */
    public ResponseEntity<ProblemDetail> create(
        ApiErrorCode errorCode,
        String detail,
        HttpServletRequest request
    ) {
        return create(errorCode, detail, List.of(), request);
    }

    /**
     * Builds a full RFC 9457 response with {@code type}, {@code title}, {@code status}, redacted {@code detail},
     * clean {@code instance}, {@code code}, {@code correlationId}, and optional {@code fieldErrors}.
     */
    public ResponseEntity<ProblemDetail> create(
        ApiErrorCode errorCode,
        String detail,
        List<FieldViolation> fieldErrors,
        HttpServletRequest request
    ) {
        ApiErrorCode resolvedCode = Objects.requireNonNull(errorCode, "errorCode must not be null");
        String sanitizedDetail = sanitizeText(detail, resolvedCode.defaultTitle());
        String correlationId = resolveCorrelationId(request);

        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(
            HttpStatusCode.valueOf(resolvedCode.httpStatus()),
            sanitizedDetail
        );
        problemDetail.setType(resolvedCode.typeUri());
        problemDetail.setTitle(resolvedCode.defaultTitle());

        if (request != null) {
            URI instance = safeInstanceUri(request.getRequestURI());
            if (instance != null) {
                problemDetail.setInstance(instance);
            }
        }

        problemDetail.setProperty(CODE_PROPERTY, resolvedCode.name());
        problemDetail.setProperty(CORRELATION_ID_PROPERTY, correlationId);

        if (fieldErrors != null && !fieldErrors.isEmpty()) {
            List<ProblemFieldErrorItem> safeItems = fieldErrors.stream()
                .map(violation -> new ProblemFieldErrorItem(
                    violation.field(),
                    sanitizeText(violation.message(), FALLBACK_FIELD_MESSAGE),
                    violation.code()
                ))
                .toList();
            problemDetail.setProperty(FIELD_ERRORS_PROPERTY, safeItems);
        }

        return ResponseEntity.status(resolvedCode.httpStatus())
            .contentType(MediaType.APPLICATION_PROBLEM_JSON)
            .body(problemDetail);
    }

    /**
     * Reads the active {@code correlationId} from MDC or resolves it from the request header.
     */
    public String resolveCorrelationId(HttpServletRequest request) {
        String mdcCorrelationId = MDC.get(CorrelationContext.CORRELATION_ID_MDC_KEY);
        if (mdcCorrelationId != null && !mdcCorrelationId.isBlank()) {
            return mdcCorrelationId;
        }
        String headerCandidate = request == null ? null : request.getHeader(CorrelationContext.CORRELATION_ID_HEADER);
        return CorrelationContext.resolveCorrelationId(headerCandidate);
    }

    /**
     * Builds a safe {@link URI} for {@code instance} by removing Servlet matrix parameters
     * ({@code ;jsessionid=}, {@code ;token=}), redacting secrets, and omitting {@code instance} if the URI is invalid.
     */
    private static URI safeInstanceUri(String requestUri) {
        if (requestUri == null || requestUri.isBlank()) {
            return null;
        }
        String withoutMatrixParams = MATRIX_PARAM_PATTERN.matcher(requestUri).replaceAll("");
        if (withoutMatrixParams.isBlank()) {
            return null;
        }
        String redacted = SensitiveDataRedactor.redact(withoutMatrixParams);
        if (redacted == null || redacted.isBlank()) {
            return null;
        }
        try {
            return URI.create(redacted);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    /**
     * Redacts sensitive data from a text value and falls back to {@code fallback} when null or blank.
     */
    private static String sanitizeText(String candidate, String fallback) {
        if (candidate == null || candidate.isBlank()) {
            return fallback;
        }
        String redacted = SensitiveDataRedactor.redact(candidate);
        return (redacted == null || redacted.isBlank()) ? fallback : redacted;
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private record ProblemFieldErrorItem(String field, String message, String code) {
    }
}
