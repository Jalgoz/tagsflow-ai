package com.tagsflow.backend.configuration;

import org.springframework.boot.diagnostics.AbstractFailureAnalyzer;
import org.springframework.boot.diagnostics.FailureAnalysis;

/**
 * Spring Boot failure analyzer that turns {@link MissingRequiredSecretException}
 * into a clear startup diagnostic message without revealing secret values.
 */
public class MissingRequiredSecretFailureAnalyzer extends AbstractFailureAnalyzer<MissingRequiredSecretException> {

    /**
     * Builds the startup failure description and recommended action using only the missing property names.
     */
    @Override
    protected FailureAnalysis analyze(Throwable rootFailure, MissingRequiredSecretException cause) {
        String missingKeys = String.join(", ", cause.getMissingPropertyKeys());
        String description = "Application startup aborted because required secret configuration property(s) "
            + "are missing, blank, or still set to a placeholder: " + missingKeys + ".";
        String action = "Configure non-blank, non-placeholder values via externalized environment variables "
            + "or your secret manager for the listed property(s) before starting with strict secret validation "
            + "enabled. Never commit secrets to source control.";
        return new FailureAnalysis(description, action, cause);
    }
}
