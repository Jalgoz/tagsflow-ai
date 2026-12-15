package com.tagsflow.backend.shared.error;

import java.net.URI;
import java.util.Locale;

/**
 * Stable catalog of machine-readable error codes shared across business modules
 * and the canonical OpenAPI 3.1 contract (RFC 9457 Problem Details).
 */
public enum ApiErrorCode {

    VALIDATION_ERROR(400, "Validation Failed"),
    MALFORMED_REQUEST(400, "Malformed Request"),
    UNAUTHENTICATED(401, "Authentication Required"),
    FORBIDDEN(403, "Access Denied"),
    RESOURCE_NOT_FOUND(404, "Resource Not Found"),
    METHOD_NOT_ALLOWED(405, "Method Not Allowed"),
    RESOURCE_VERSION_CONFLICT(409, "Resource Version Conflict"),
    WORKSPACE_CAPACITY_EXCEEDED(409, "Workspace Capacity Exceeded"),
    IDEMPOTENCY_KEY_CONFLICT(409, "Idempotency Key Conflict"),
    CONFLICT(409, "Conflict"),
    UNSUPPORTED_MEDIA_TYPE(415, "Unsupported Media Type"),
    BUSINESS_RULE_VIOLATION(422, "Business Rule Violation"),
    RATE_LIMIT_EXCEEDED(429, "Rate Limit Exceeded"),
    INTERNAL_SERVER_ERROR(500, "Internal Server Error"),
    PROVIDER_NOT_IMPLEMENTED(501, "Provider Not Implemented"),
    UPSTREAM_SERVICE_ERROR(502, "Upstream Service Error");

    private static final String PROBLEM_TYPE_PREFIX = "urn:tagsflow:problem:";

    private final int httpStatus;
    private final String defaultTitle;
    private final URI typeUri;

    ApiErrorCode(int httpStatus, String defaultTitle) {
        this.httpStatus = httpStatus;
        this.defaultTitle = defaultTitle;
        this.typeUri = URI.create(PROBLEM_TYPE_PREFIX + name().toLowerCase(Locale.ROOT).replace('_', '-'));
    }

    /**
     * Returns the HTTP status code mapped to this error (4xx or 5xx).
     */
    public int httpStatus() {
        return httpStatus;
    }

    /**
     * Returns the safe default title used in the RFC 9457 {@code title} field.
     */
    public String defaultTitle() {
        return defaultTitle;
    }

    /**
     * Returns the unique {@code urn:tagsflow:problem:<slug>} URI used in the RFC 9457 {@code type} field.
     */
    public URI typeUri() {
        return typeUri;
    }
}
