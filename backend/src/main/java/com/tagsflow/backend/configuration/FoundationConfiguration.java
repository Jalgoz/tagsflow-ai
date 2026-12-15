package com.tagsflow.backend.configuration;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

/**
 * Base infrastructure configuration that registers early secret validation
 * and the HTTP correlation ID filter with highest priority.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(FoundationSecurityProperties.class)
public class FoundationConfiguration {

    /**
     * Registers the post-processor that checks required secrets during application startup.
     */
    @Bean
    static RequiredSecretsValidator requiredSecretsValidator() {
        return new RequiredSecretsValidator();
    }

    /**
     * Registers {@link CorrelationIdFilter} for all routes with the highest precedence.
     */
    @Bean
    FilterRegistrationBean<CorrelationIdFilter> correlationIdFilterRegistration() {
        FilterRegistrationBean<CorrelationIdFilter> registration = new FilterRegistrationBean<>();
        registration.setFilter(new CorrelationIdFilter());
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
        registration.addUrlPatterns("/*");
        return registration;
    }
}
