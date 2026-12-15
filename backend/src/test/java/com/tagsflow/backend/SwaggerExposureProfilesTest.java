package com.tagsflow.backend;

import com.tagsflow.backend.configuration.openapi.OpenApiExposureProperties;
import com.tagsflow.backend.shared.diagnostics.CorrelationContext;
import com.tagsflow.backend.shared.error.ApiErrorCode;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.http.MediaType;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SwaggerExposureProfilesTest {

    private static final String SWAGGER_UI_PATH = "/swagger-ui/index.html";
    private static final String SWAGGER_CONFIG_PATH = "/v3/api-docs/swagger-config";
    private static final String API_DOCS_PATH = "/v3/api-docs";
    private static final String CANONICAL_SPEC_PATH = "/openapi/tagsflow-api-v1.yaml";
    private static final String ACTUATOR_HEALTH_PATH = "/actuator/health";
    private static final String ACTUATOR_ENV_PATH = "/actuator/env";
    private static final String UNKNOWN_API_ROUTE = "/api/v1/workspaces/00000000-0000-0000-0000-000000000001";
    private static final String FORBIDDEN_BUSINESS_PREFIX = "/api/v1";

    private static final List<String> DOC_ENDPOINTS = List.of(
        SWAGGER_UI_PATH,
        SWAGGER_CONFIG_PATH,
        API_DOCS_PATH,
        CANONICAL_SPEC_PATH
    );

    private static final List<String> PATH_TRAVERSAL_PROBES = List.of(
        "/openapi/../application.yml",
        "/openapi/%2e%2e/application-prod.yml"
    );

    private static final List<String> FORBIDDEN_SPEC_PATTERNS = List.of(
        "gsk_",
        "Bearer ",
        "JSESSIONID",
        "change-me-",
        "client_secret"
    );

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final HttpClient httpClient = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(5))
        .build();

    @Test
    void exposesSwaggerUiApiDocsAndCanonicalSpecWhileKeepingActuatorClosedInLocalProfile() throws Exception {
        assertDocsExposedAndActuatorClosed("local");
    }

    @Test
    void exposesSwaggerUiApiDocsAndCanonicalSpecWhileKeepingActuatorClosedInStagingProfile() throws Exception {
        assertDocsExposedAndActuatorClosed("staging");
    }

    @Test
    void disablesSwaggerUiApiDocsAndCanonicalSpecInDefaultProfile() throws Exception {
        try (ConfigurableApplicationContext context = startApplication(null)) {
            assertThat(context.getBean(OpenApiExposureProperties.class).serveCanonicalSpec()).isFalse();
            int port = extractPort(context);

            assertDocsDisabledWithProblemDetails(port);
            assertMinimalActuatorHealthAndClosedEnv(port);
        }
    }

    @Test
    void disablesSwaggerUiApiDocsAndCanonicalSpecAndPreservesProblemDetailsInProdProfile() throws Exception {
        try (ConfigurableApplicationContext context = startApplication(
            "prod",
            "DB_PASSWORD=prod-test-db-password",
            "SESSION_SECRET=prod-test-session-secret",
            "ENCRYPTION_MASTER_KEY=prod-test-encryption-key",
            "KEYCLOAK_CLIENT_SECRET=prod-test-keycloak-secret"
        )) {
            assertThat(context.getBean(OpenApiExposureProperties.class).serveCanonicalSpec()).isFalse();
            int port = extractPort(context);

            assertDocsDisabledWithProblemDetails(port);
            assertMinimalActuatorHealthAndClosedEnv(port);

            HttpResponse<String> unknownRouteResponse = get(port, UNKNOWN_API_ROUTE);
            assertThat(unknownRouteResponse.statusCode()).isEqualTo(404);
            assertProblemNotFound(unknownRouteResponse, UNKNOWN_API_ROUTE);
        }
    }

    private void assertDocsExposedAndActuatorClosed(String profile) throws Exception {
        try (ConfigurableApplicationContext context = startApplication(profile)) {
            assertThat(context.getBean(OpenApiExposureProperties.class).serveCanonicalSpec()).isTrue();
            int port = extractPort(context);

            HttpResponse<String> swaggerUiResponse = get(port, SWAGGER_UI_PATH);
            assertThat(swaggerUiResponse.statusCode())
                .as("Expected 200 on %s in profile %s", SWAGGER_UI_PATH, profile)
                .isEqualTo(200);
            assertThat(swaggerUiResponse.body()).containsIgnoringCase("swagger");

            HttpResponse<String> swaggerConfigResponse = get(port, SWAGGER_CONFIG_PATH);
            assertThat(swaggerConfigResponse.statusCode())
                .as("Expected 200 on %s in profile %s", SWAGGER_CONFIG_PATH, profile)
                .isEqualTo(200);
            JsonNode swaggerConfig = objectMapper.readTree(swaggerConfigResponse.body());
            assertThat(swaggerConfig.path("url").asString()).isEqualTo(CANONICAL_SPEC_PATH);

            HttpResponse<String> apiDocsResponse = get(port, API_DOCS_PATH);
            assertThat(apiDocsResponse.statusCode())
                .as("Expected 200 on %s in profile %s", API_DOCS_PATH, profile)
                .isEqualTo(200);
            JsonNode apiDocs = objectMapper.readTree(apiDocsResponse.body());
            assertThat(apiDocs.path("openapi").asString()).startsWith("3.1.");
            assertThat(apiDocs.path("info").path("title").asString()).isEqualTo("TagsFlow AI Cloud API");
            JsonNode paths = apiDocs.path("paths");
            if (!paths.isMissingNode() && paths.isObject()) {
                assertThat(paths.propertyNames())
                    .noneMatch(path -> path.startsWith(FORBIDDEN_BUSINESS_PREFIX));
            }

            HttpResponse<String> canonicalSpecResponse = get(port, CANONICAL_SPEC_PATH);
            assertThat(canonicalSpecResponse.statusCode())
                .as("Expected 200 on %s in profile %s", CANONICAL_SPEC_PATH, profile)
                .isEqualTo(200);
            String yamlBody = canonicalSpecResponse.body();
            assertThat(yamlBody)
                .contains("openapi: 3.1.0")
                .contains("TagsFlow AI Cloud API")
                .contains("ProblemDetail");
            for (String forbidden : FORBIDDEN_SPEC_PATTERNS) {
                assertThat(yamlBody)
                    .as("Canonical OpenAPI spec must not contain secret pattern '%s'", forbidden)
                    .doesNotContain(forbidden);
            }

            HttpResponse<String> otherOpenApiFile = get(port, "/openapi/other.yaml");
            assertThat(otherOpenApiFile.statusCode())
                .as("Only the canonical OpenAPI file may be served under /openapi/")
                .isEqualTo(404);

            for (String traversalProbe : PATH_TRAVERSAL_PROBES) {
                HttpResponse<String> traversalResponse = get(port, traversalProbe);
                assertThat(traversalResponse.statusCode())
                    .as("Path traversal probe %s must be rejected in profile %s", traversalProbe, profile)
                    .isNotEqualTo(200)
                    .isIn(400, 404);
                assertThat(traversalResponse.body())
                    .as("Path traversal probe %s must never leak YAML configuration", traversalProbe)
                    .doesNotContain("spring:")
                    .doesNotContain("datasource:")
                    .doesNotContain("management:")
                    .doesNotContain("keycloak");
            }

            assertMinimalActuatorHealthAndClosedEnv(port);
        }
    }

    private void assertDocsDisabledWithProblemDetails(int port) throws Exception {
        for (String endpoint : DOC_ENDPOINTS) {
            HttpResponse<String> response = get(port, endpoint);
            assertThat(response.statusCode())
                .as("Expected 404 on %s when docs are disabled", endpoint)
                .isEqualTo(404);
            assertProblemNotFound(response, endpoint);
        }
    }

    private void assertProblemNotFound(HttpResponse<String> response, String expectedInstance) throws Exception {
        assertThat(response.headers().firstValue("Content-Type"))
            .isPresent()
            .get()
            .asString()
            .startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);

        String headerCorrelationId = response.headers()
            .firstValue(CorrelationContext.CORRELATION_ID_HEADER)
            .orElse(null);
        assertThat(headerCorrelationId).isNotBlank();

        JsonNode body = objectMapper.readTree(response.body());
        assertThat(body.path("status").asInt()).isEqualTo(404);
        assertThat(body.path("code").asString()).isEqualTo(ApiErrorCode.RESOURCE_NOT_FOUND.name());
        assertThat(body.path("type").asString()).isEqualTo(ApiErrorCode.RESOURCE_NOT_FOUND.typeUri().toString());
        assertThat(body.path("instance").asString()).isEqualTo(expectedInstance);
        assertThat(body.path("correlationId").asString()).isEqualTo(headerCorrelationId);
    }

    private void assertMinimalActuatorHealthAndClosedEnv(int port) throws Exception {
        HttpResponse<String> healthResponse = get(port, ACTUATOR_HEALTH_PATH);
        assertThat(healthResponse.statusCode()).isEqualTo(200);
        JsonNode healthBody = objectMapper.readTree(healthResponse.body());
        assertThat(healthBody.path("status").asString()).isEqualTo("UP");
        assertThat(healthBody.has("details")).isFalse();
        assertThat(healthBody.has("components")).isFalse();

        HttpResponse<String> envResponse = get(port, ACTUATOR_ENV_PATH);
        assertThat(envResponse.statusCode()).isEqualTo(404);
    }

    private ConfigurableApplicationContext startApplication(String profile, String... extraProperties) {
        List<String> properties = new ArrayList<>();
        properties.add("spring.main.banner-mode=off");
        properties.add(TestAutoConfigExclusions.EXCLUDE_PERSISTENCE_AUTO_CONFIG);
        properties.addAll(List.of(extraProperties));

        SpringApplicationBuilder builder = new SpringApplicationBuilder(TagsflowBackendApplication.class)
            .web(WebApplicationType.SERVLET)
            .properties(properties.toArray(String[]::new));

        if (profile != null) {
            builder.profiles(profile);
        }

        return builder.run("--server.port=0");
    }

    private static int extractPort(ConfigurableApplicationContext context) {
        return ((WebServerApplicationContext) context).getWebServer().getPort();
    }

    private HttpResponse<String> get(int port, String path) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
            .timeout(Duration.ofSeconds(5))
            .GET()
            .build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
