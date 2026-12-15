package com.tagsflow.backend.shared.error;

/**
 * Represents a safe validation error for a single field.
 * It never stores the rejected value so secrets are never echoed back.
 */
public record FieldViolation(String field, String message, String code) {

    public FieldViolation {
        if (field == null || field.isBlank()) {
            throw new IllegalArgumentException("field must not be null or blank");
        }
        if (message == null || message.isBlank()) {
            throw new IllegalArgumentException("message must not be null or blank");
        }
        code = (code == null || code.isBlank()) ? null : code;
    }

    /**
     * Creates a field violation without an extra constraint code.
     */
    public FieldViolation(String field, String message) {
        this(field, message, null);
    }
}
