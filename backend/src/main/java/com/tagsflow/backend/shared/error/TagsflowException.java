package com.tagsflow.backend.shared.error;

import java.util.List;
import java.util.Objects;

/**
 * Pure Java domain and application exception that carries an {@link ApiErrorCode},
 * a client-safe detail message, and optional field violations without depending on Spring or HTTP.
 */
public class TagsflowException extends RuntimeException {

    private final ApiErrorCode errorCode;
    private final String safeDetail;
    private final List<FieldViolation> fieldErrors;

    public TagsflowException(ApiErrorCode errorCode, String safeDetail) {
        this(errorCode, safeDetail, List.of(), null);
    }

    public TagsflowException(ApiErrorCode errorCode, String safeDetail, List<FieldViolation> fieldErrors) {
        this(errorCode, safeDetail, fieldErrors, null);
    }

    public TagsflowException(
        ApiErrorCode errorCode,
        String safeDetail,
        List<FieldViolation> fieldErrors,
        Throwable cause
    ) {
        super(resolveDetail(errorCode, safeDetail), cause);
        this.errorCode = Objects.requireNonNull(errorCode, "errorCode must not be null");
        this.safeDetail = resolveDetail(errorCode, safeDetail);
        this.fieldErrors = fieldErrors == null ? List.of() : List.copyOf(fieldErrors);
    }

    /**
     * Returns the stable error code from {@link ApiErrorCode}.
     */
    public ApiErrorCode getErrorCode() {
        return errorCode;
    }

    /**
     * Returns the safe message intended for the RFC 9457 {@code detail} field.
     */
    public String getSafeDetail() {
        return safeDetail;
    }

    /**
     * Returns the immutable list of field violations (empty if none apply).
     */
    public List<FieldViolation> getFieldErrors() {
        return fieldErrors;
    }

    /** Creates a 404 {@code RESOURCE_NOT_FOUND} error (also used to hide out-of-scope resources against IDOR). */
    public static TagsflowException notFound(String safeDetail) {
        return new TagsflowException(ApiErrorCode.RESOURCE_NOT_FOUND, safeDetail);
    }

    /** Creates a 403 {@code FORBIDDEN} error for insufficient permissions or CSRF failures inside an authorized scope. */
    public static TagsflowException forbidden(String safeDetail) {
        return new TagsflowException(ApiErrorCode.FORBIDDEN, safeDetail);
    }

    /** Creates a 401 {@code UNAUTHENTICATED} error when no valid user session is present. */
    public static TagsflowException unauthenticated(String safeDetail) {
        return new TagsflowException(ApiErrorCode.UNAUTHENTICATED, safeDetail);
    }

    /** Creates a 409 {@code RESOURCE_VERSION_CONFLICT} error when an optimistic locking check ({@code expectedVersion}) fails. */
    public static TagsflowException versionConflict(String safeDetail) {
        return new TagsflowException(ApiErrorCode.RESOURCE_VERSION_CONFLICT, safeDetail);
    }

    /** Creates a 422 {@code BUSINESS_RULE_VIOLATION} error when a semantic domain rule fails. */
    public static TagsflowException domainValidation(String safeDetail) {
        return new TagsflowException(ApiErrorCode.BUSINESS_RULE_VIOLATION, safeDetail);
    }

    /** Creates a 422 {@code BUSINESS_RULE_VIOLATION} error with specific field violations. */
    public static TagsflowException domainValidation(String safeDetail, List<FieldViolation> fieldErrors) {
        return new TagsflowException(ApiErrorCode.BUSINESS_RULE_VIOLATION, safeDetail, fieldErrors);
    }

    /** Creates a 409 {@code WORKSPACE_CAPACITY_EXCEEDED} error when a workspace reaches the 20-membership limit. */
    public static TagsflowException workspaceCapacityExceeded(String safeDetail) {
        return new TagsflowException(ApiErrorCode.WORKSPACE_CAPACITY_EXCEEDED, safeDetail);
    }

    /** Creates a 409 {@code IDEMPOTENCY_KEY_CONFLICT} error when an idempotency key is reused with a different payload. */
    public static TagsflowException idempotencyKeyConflict(String safeDetail) {
        return new TagsflowException(ApiErrorCode.IDEMPOTENCY_KEY_CONFLICT, safeDetail);
    }

    /** Creates a generic 409 {@code CONFLICT} error for state or uniqueness conflicts. */
    public static TagsflowException conflict(String safeDetail) {
        return new TagsflowException(ApiErrorCode.CONFLICT, safeDetail);
    }

    /** Creates a 429 {@code RATE_LIMIT_EXCEEDED} error when the caller exceeds the allowed request rate. */
    public static TagsflowException rateLimitExceeded(String safeDetail) {
        return new TagsflowException(ApiErrorCode.RATE_LIMIT_EXCEEDED, safeDetail);
    }

    /** Creates a 501 {@code PROVIDER_NOT_IMPLEMENTED} error for AI providers recognized by the contract but not yet implemented. */
    public static TagsflowException providerNotImplemented(String safeDetail) {
        return new TagsflowException(ApiErrorCode.PROVIDER_NOT_IMPLEMENTED, safeDetail);
    }

    /** Creates a 502 {@code UPSTREAM_SERVICE_ERROR} for a normalized external service failure (such as Keycloak or Groq). */
    public static TagsflowException upstreamError(String safeDetail) {
        return new TagsflowException(ApiErrorCode.UPSTREAM_SERVICE_ERROR, safeDetail);
    }

    /** Creates a 502 {@code UPSTREAM_SERVICE_ERROR} while keeping the underlying cause for internal logging only. */
    public static TagsflowException upstreamError(String safeDetail, Throwable cause) {
        return new TagsflowException(ApiErrorCode.UPSTREAM_SERVICE_ERROR, safeDetail, List.of(), cause);
    }

    /** Resolves the safe detail text, falling back to the error code's default title if blank. */
    private static String resolveDetail(ApiErrorCode errorCode, String safeDetail) {
        ApiErrorCode nonNullCode = Objects.requireNonNull(errorCode, "errorCode must not be null");
        return (safeDetail == null || safeDetail.isBlank()) ? nonNullCode.defaultTitle() : safeDetail;
    }
}
