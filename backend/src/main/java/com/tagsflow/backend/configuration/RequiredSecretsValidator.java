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
import java.util.List;
import java.util.Locale;
import java.util.Objects;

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

    @Override
    public void postProcessBeanFactory(ConfigurableListableBeanFactory beanFactory) {
        validate(Objects.requireNonNull(
            this.environment,
            "Environment must be set before validating required secrets"
        ));
    }

    public void validate(Environment env) {
        rejectIncompatibleProfiles(env);
        FoundationSecurityProperties properties = Binder.get(env)
            .bindOrCreate(FoundationSecurityProperties.PREFIX, FoundationSecurityProperties.class);
        validate(properties);
    }

    public void validate(FoundationSecurityProperties properties) {
        if (!properties.strictSecrets()) {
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

    private static void rejectIncompatibleProfiles(Environment env) {
        boolean prodActive = false;
        boolean compatActive = false;
        for (String profile : env.getActiveProfiles()) {
            if (PROD_PROFILE.equalsIgnoreCase(profile)) {
                prodActive = true;
            } else if (COMPAT_PROFILE.equalsIgnoreCase(profile)) {
                compatActive = true;
            }
        }
        if (prodActive && compatActive) {
            throw new IllegalStateException(
                "Incompatible active Spring profiles: 'prod' and 'compat' cannot be enabled simultaneously."
            );
        }
    }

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
