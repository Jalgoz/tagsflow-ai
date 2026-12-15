package com.tagsflow.backend.configuration;

import java.util.List;

public final class MissingRequiredSecretException extends RuntimeException {

    private final List<String> missingPropertyKeys;

    public MissingRequiredSecretException(List<String> missingPropertyKeys) {
        super(buildSafeMessage(missingPropertyKeys));
        this.missingPropertyKeys = List.copyOf(missingPropertyKeys);
    }

    public List<String> getMissingPropertyKeys() {
        return missingPropertyKeys;
    }

    private static String buildSafeMessage(List<String> missingPropertyKeys) {
        if (missingPropertyKeys == null || missingPropertyKeys.isEmpty()) {
            throw new IllegalArgumentException("missingPropertyKeys must not be null or empty");
        }
        return "Missing, blank, or placeholder required secret configuration property(s): "
            + String.join(", ", missingPropertyKeys);
    }
}
