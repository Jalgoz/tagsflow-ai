package com.tagsflow.backend.configuration.openapi;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.SpecVersion;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

import java.io.IOException;
import java.util.List;

/**
 * Conditional OpenAPI 3.1 and Swagger UI documentation configuration.
 * Exposes API metadata and {@code /openapi/tagsflow-api-v1.yaml} only in enabled profiles ({@code local}, {@code staging}).
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(OpenApiExposureProperties.class)
public class OpenApiDocumentationConfiguration {

    private static final String SPRINGDOC_API_DOCS_PREFIX = "springdoc.api-docs";
    private static final String ENABLED_PROPERTY = "enabled";

    private static final String API_TITLE = "TagsFlow AI Cloud API";
    private static final String API_VERSION = "1.0.0";
    private static final String API_DESCRIPTION = "Canonical OpenAPI 3.1 contract for TagsFlow AI Cloud MVP.";
    private static final String API_SERVER_URL = "/api/v1";
    private static final String API_SERVER_DESCRIPTION = "TagsFlow AI Cloud API v1";

    public static final String CANONICAL_SPEC_URL_PATH = "/openapi/tagsflow-api-v1.yaml";
    private static final String CANONICAL_SPEC_HANDLER_PATTERN = "/openapi/*";
    private static final String CANONICAL_SPEC_CLASSPATH_DIRECTORY = "classpath:/openapi/";
    private static final String CANONICAL_SPEC_FILENAME = "tagsflow-api-v1.yaml";

    /**
     * Registers the {@link OpenAPI} 3.1 metadata bean when {@code springdoc.api-docs.enabled=true}.
     */
    @Bean
    @ConditionalOnProperty(prefix = SPRINGDOC_API_DOCS_PREFIX, name = ENABLED_PROPERTY, havingValue = "true")
    OpenAPI tagsflowOpenApi() {
        return new OpenAPI(SpecVersion.V31)
            .info(new Info()
                .title(API_TITLE)
                .version(API_VERSION)
                .description(API_DESCRIPTION))
            .servers(List.of(new Server()
                .url(API_SERVER_URL)
                .description(API_SERVER_DESCRIPTION)));
    }

    /**
     * Registers the static resource handler that serves only {@code tagsflow-api-v1.yaml} when {@code tagsflow.openapi.serve-canonical-spec=true}.
     */
    @Bean
    @ConditionalOnProperty(
        prefix = OpenApiExposureProperties.PREFIX,
        name = OpenApiExposureProperties.SERVE_CANONICAL_SPEC_PROPERTY,
        havingValue = "true"
    )
    WebMvcConfigurer canonicalOpenApiSpecWebMvcConfigurer() {
        return new WebMvcConfigurer() {
            @Override
            public void addResourceHandlers(ResourceHandlerRegistry registry) {
                registry.addResourceHandler(CANONICAL_SPEC_HANDLER_PATTERN)
                    .addResourceLocations(CANONICAL_SPEC_CLASSPATH_DIRECTORY)
                    .resourceChain(false)
                    .addResolver(new ExactClasspathFileResourceResolver(CANONICAL_SPEC_FILENAME));
            }
        };
    }

    /**
     * Strict resource resolver that only allows reading the exact configured classpath file,
     * blocking arbitrary file reads or path traversal attempts under {@code /openapi/*}.
     */
    private static final class ExactClasspathFileResourceResolver extends PathResourceResolver {

        private final String targetFilename;

        private ExactClasspathFileResourceResolver(String targetFilename) {
            this.targetFilename = targetFilename;
        }

        /**
         * Returns the classpath resource only when {@code resourcePath} matches {@code targetFilename} exactly.
         */
        @Override
        protected Resource getResource(String resourcePath, Resource location) throws IOException {
            if (!targetFilename.equals(resourcePath)) {
                return null;
            }
            Resource candidate = location.createRelative(targetFilename);
            return candidate.exists() && candidate.isReadable() ? candidate : null;
        }
    }
}
