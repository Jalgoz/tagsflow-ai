package com.tagsflow.backend.configuration.openapi;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Typed properties ({@code tagsflow.openapi.*}) that control whether the backend serves
 * the canonical OpenAPI 3.1 file (disabled by default and in production).
 */
@ConfigurationProperties(prefix = OpenApiExposureProperties.PREFIX)
public record OpenApiExposureProperties(
    @DefaultValue("false") boolean serveCanonicalSpec
) {

    public static final String PREFIX = "tagsflow.openapi";
    public static final String SERVE_CANONICAL_SPEC_PROPERTY = "serve-canonical-spec";
}
