package com.tagsflow.backend.configuration;

import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.context.EnvironmentAware;
import org.springframework.core.Ordered;
import org.springframework.core.PriorityOrdered;
import org.springframework.core.env.Environment;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Early startup validator ({@link BeanFactoryPostProcessor}) that stops the app in production
 * or when {@code strict-secrets=true} if required secrets are missing or if {@code prod} and {@code compat} profiles are combined.
 */
public class RequiredSecretsValidator implements BeanFactoryPostProcessor, EnvironmentAware, PriorityOrdered {

    private static final String PROD_PROFILE = "prod";
    private static final String COMPAT_PROFILE = "compat";
    private static final String PLACEHOLDER_PREFIX = "change-me-";

    private Environment environment;

    @Override
    public void setEnvironment(Environment environment) {
        this.environment = environment;
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }

    /**
     * Runs secret validation before application beans are instantiated.
     */
    @Override
    public void postProcessBeanFactory(ConfigurableListableBeanFactory beanFactory) {
        validate(Objects.requireNonNull(
            this.environment,
            "Environment must be set before validating required secrets"
        ));
    }

    /**
     * Checks active Spring profiles and binds {@link FoundationSecurityProperties} from the {@link Environment} to validate secrets.
     */
    public void validate(Environment env) {
        String[] activeProfiles = env.getActiveProfiles();
        String[] effectiveProfiles = activeProfiles.length == 0 ? env.getDefaultProfiles() : activeProfiles;
        boolean productionProfile = Arrays.stream(effectiveProfiles).anyMatch(PROD_PROFILE::equalsIgnoreCase);
        if (productionProfile && Arrays.stream(effectiveProfiles).anyMatch(COMPAT_PROFILE::equalsIgnoreCase)) {
            throw new IllegalStateException(
                "Incompatible active Spring profiles: 'prod' and 'compat' cannot be enabled simultaneously."
            );
        }

        FoundationSecurityProperties properties = Binder.get(env)
            .bindOrCreate(FoundationSecurityProperties.PREFIX, FoundationSecurityProperties.class);
        validate(properties, productionProfile);
    }

    /**
     * Validates a {@link FoundationSecurityProperties} instance directly outside the production profile.
     */
    public void validate(FoundationSecurityProperties properties) {
        validate(properties, false);
    }

    /**
     * Checks all required secrets when either {@code productionProfile} or {@code strictSecrets} is enabled.
     */
    private void validate(FoundationSecurityProperties properties, boolean productionProfile) {
        if (!productionProfile && !properties.strictSecrets()) {
            return;
        }

        List<String> invalidKeys = new ArrayList<>();
        requireValidSecret(
            FoundationSecurityProperties.DATABASE_PASSWORD_PROPERTY,
            properties.databasePassword(),
            invalidKeys
        );
        requireValidSecret(
            FoundationSecurityProperties.SESSION_SECRET_PROPERTY,
            properties.sessionSecret(),
            invalidKeys
        );
        requireValidSecret(
            FoundationSecurityProperties.ENCRYPTION_MASTER_KEY_PROPERTY,
            properties.encryptionMasterKey(),
            invalidKeys
        );
        requireValidSecret(
            FoundationSecurityProperties.KEYCLOAK_CLIENT_SECRET_PROPERTY,
            properties.keycloakClientSecret(),
            invalidKeys
        );

        if (!invalidKeys.isEmpty()) {
            throw new MissingRequiredSecretException(invalidKeys);
        }
    }

    /**
     * Checks that a secret value is not null, blank, or starting with the {@code change-me-} placeholder prefix.
     */
    private static void requireValidSecret(String propertyKey, String value, List<String> invalidKeys) {
        if (!StringUtils.hasText(value)) {
            invalidKeys.add(propertyKey);
            return;
        }
        if (value.trim().toLowerCase(Locale.ROOT).startsWith(PLACEHOLDER_PREFIX)) {
            invalidKeys.add(propertyKey);
        }
    }
}
