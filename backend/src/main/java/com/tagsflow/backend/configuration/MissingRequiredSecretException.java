package com.tagsflow.backend.configuration;

import java.util.List;

/**
 * Exception thrown at startup when a required secret is missing or still uses a placeholder value.
 * It only lists the missing property names and never includes secret values.
 */
public final class MissingRequiredSecretException extends RuntimeException {

    private final List<String> missingPropertyKeys;

    /**
     * Creates the exception with an immutable list of missing or invalid property keys.
     */
    public MissingRequiredSecretException(List<String> missingPropertyKeys) {
        super(buildSafeMessage(missingPropertyKeys));
        this.missingPropertyKeys = List.copyOf(missingPropertyKeys);
    }

    /**
     * Returns the configuration property names that need valid secret values.
     */
    public List<String> getMissingPropertyKeys() {
        return missingPropertyKeys;
    }

    /**
     * Builds a safe error message listing only the missing property names.
     */
    private static String buildSafeMessage(List<String> missingPropertyKeys) {
        if (missingPropertyKeys == null || missingPropertyKeys.isEmpty()) {
            throw new IllegalArgumentException("missingPropertyKeys must not be null or empty");
        }
        return "Missing, blank, or placeholder required secret configuration property(s): "
            + String.join(", ", missingPropertyKeys);
    }
}
