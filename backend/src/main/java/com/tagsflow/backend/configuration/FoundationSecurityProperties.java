package com.tagsflow.backend.configuration;

import com.tagsflow.backend.shared.diagnostics.SensitiveDataRedactor;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Typed properties ({@code tagsflow.security.*}) holding required startup secrets
 * and the {@code strictSecrets} flag for fail-fast validation.
 */
@ConfigurationProperties(prefix = FoundationSecurityProperties.PREFIX)
public record FoundationSecurityProperties(
    @DefaultValue("false") boolean strictSecrets,
    String databasePassword,
    String sessionSecret,
    String encryptionMasterKey,
    String keycloakClientSecret
) {

    public static final String PREFIX = "tagsflow.security";
    public static final String DATABASE_PASSWORD_PROPERTY = PREFIX + ".database-password";
    public static final String SESSION_SECRET_PROPERTY = PREFIX + ".session-secret";
    public static final String ENCRYPTION_MASTER_KEY_PROPERTY = PREFIX + ".encryption-master-key";
    public static final String KEYCLOAK_CLIENT_SECRET_PROPERTY = PREFIX + ".keycloak-client-secret";

    /**
     * Returns a safe string representation with all secret fields redacted so they cannot leak into logs.
     */
    @Override
    public String toString() {
        return "FoundationSecurityProperties["
            + "strictSecrets=" + strictSecrets
            + ", databasePassword=" + SensitiveDataRedactor.REDACTED_PLACEHOLDER
            + ", sessionSecret=" + SensitiveDataRedactor.REDACTED_PLACEHOLDER
            + ", encryptionMasterKey=" + SensitiveDataRedactor.REDACTED_PLACEHOLDER
            + ", keycloakClientSecret=" + SensitiveDataRedactor.REDACTED_PLACEHOLDER
            + "]";
    }
}
