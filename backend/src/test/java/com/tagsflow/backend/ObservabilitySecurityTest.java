package com.tagsflow.backend;

import com.tagsflow.backend.shared.diagnostics.CorrelationContext;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.observation.ObservationRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = TestAutoConfigExclusions.EXCLUDE_PERSISTENCE_AUTO_CONFIG)
@AutoConfigureMockMvc
class ObservabilitySecurityTest {

    private static final List<String> HEALTH_ENDPOINTS = List.of(
        "/actuator/health",
        "/actuator/health/liveness",
        "/actuator/health/readiness"
    );
    private static final List<String> CLOSED_ACTUATOR_ENDPOINTS = List.of(
        "/actuator/env",
        "/actuator/beans",
        "/actuator/configprops",
        "/actuator/heapdump",
        "/actuator/metrics",
        "/actuator/mappings"
    );
    private static final List<String> DISABLED_DOC_ENDPOINTS = List.of(
        "/swagger-ui/index.html",
        "/swagger-ui.html",
        "/v3/api-docs"
    );

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ObservationRegistry observationRegistry;

    @Autowired
    private MeterRegistry meterRegistry;

    @Test
    void exposesMinimalHealthAndProbesWithoutDetailsOrComponentsInDefaultProfile() throws Exception {
        for (String endpoint : HEALTH_ENDPOINTS) {
            MvcResult result = mockMvc.perform(get(endpoint))
                .andExpect(status().isOk())
                .andReturn();

            JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
            assertThat(body.get("status").asString()).isEqualTo("UP");
            assertThat(body.has("details")).isFalse();
            assertThat(body.has("components")).isFalse();
            if ("/actuator/health".equals(endpoint)) {
                assertThat(body.propertyNames()).containsOnly("status", "groups");
            } else {
                assertThat(body.propertyNames()).containsOnly("status");
            }
        }
    }

    @Test
    void closesSensitiveActuatorEndpointsInDefaultProfile() throws Exception {
        for (String endpoint : CLOSED_ACTUATOR_ENDPOINTS) {
            mockMvc.perform(get(endpoint))
                .andExpect(status().isNotFound());
        }
    }

    @Test
    void disablesSwaggerAndOpenApiDocsInDefaultProfile() throws Exception {
        for (String endpoint : DISABLED_DOC_ENDPOINTS) {
            mockMvc.perform(get(endpoint))
                .andExpect(status().isNotFound());
        }
    }

    @Test
    void propagatesSafeCorrelationIdAndReplacesInvalidOrMissingHeaders() throws Exception {
        MvcResult generatedResult = mockMvc.perform(get("/actuator/health"))
            .andExpect(status().isOk())
            .andReturn();
        String generatedHeader = generatedResult.getResponse().getHeader(CorrelationContext.CORRELATION_ID_HEADER);
        assertThat(generatedHeader).isNotBlank();
        assertThat(UUID.fromString(generatedHeader)).isNotNull();

        String safeIncoming = "req-trace_123.abc";
        MvcResult echoedResult = mockMvc.perform(get("/actuator/health").header(CorrelationContext.CORRELATION_ID_HEADER, safeIncoming))
            .andExpect(status().isOk())
            .andReturn();
        assertThat(echoedResult.getResponse().getHeader(CorrelationContext.CORRELATION_ID_HEADER)).isEqualTo(safeIncoming);

        String unsafeIncoming = "bad value <script>alert(1)</script>";
        MvcResult sanitizedResult = mockMvc.perform(get("/actuator/health").header(CorrelationContext.CORRELATION_ID_HEADER, unsafeIncoming))
            .andExpect(status().isOk())
            .andReturn();
        String sanitizedHeader = sanitizedResult.getResponse().getHeader(CorrelationContext.CORRELATION_ID_HEADER);
        assertThat(sanitizedHeader)
            .isNotBlank()
            .isNotEqualTo(unsafeIncoming);
        assertThat(UUID.fromString(sanitizedHeader)).isNotNull();
    }

    @Test
    void initializesMicrometerAndObservationRegistriesWithoutExternalCollector() {
        assertThat(observationRegistry).isNotNull();
        assertThat(meterRegistry).isNotNull();
    }

    @Test
    void keepsActuatorClosedAndSwaggerDisabledInProdProfile() throws Exception {
        try (ConfigurableApplicationContext context = new SpringApplicationBuilder(TagsflowBackendApplication.class)
            .web(WebApplicationType.SERVLET)
            .profiles("prod")
            .properties(
                "server.port=0",
                "spring.main.banner-mode=off",
                TestAutoConfigExclusions.EXCLUDE_PERSISTENCE_AUTO_CONFIG,
                "DB_PASSWORD=prod-test-db-password",
                "SESSION_SECRET=prod-test-session-secret",
                "ENCRYPTION_MASTER_KEY=prod-test-encryption-key",
                "KEYCLOAK_CLIENT_SECRET=prod-test-keycloak-secret"
            )
            .run()) {

            int port = ((WebServerApplicationContext) context).getWebServer().getPort();
            HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();

            for (String endpoint : HEALTH_ENDPOINTS) {
                HttpResponse<String> response = client.send(
                    HttpRequest.newBuilder(URI.create("http://localhost:" + port + endpoint)).GET().build(),
                    HttpResponse.BodyHandlers.ofString()
                );
                assertThat(response.statusCode()).isEqualTo(200);
                JsonNode body = objectMapper.readTree(response.body());
                assertThat(body.get("status").asString()).isEqualTo("UP");
                assertThat(body.has("details")).isFalse();
                assertThat(body.has("components")).isFalse();
                assertThat(response.headers().firstValue(CorrelationContext.CORRELATION_ID_HEADER)).isPresent();
            }

            for (String endpoint : CLOSED_ACTUATOR_ENDPOINTS) {
                HttpResponse<String> response = client.send(
                    HttpRequest.newBuilder(URI.create("http://localhost:" + port + endpoint)).GET().build(),
                    HttpResponse.BodyHandlers.ofString()
                );
                assertThat(response.statusCode())
                    .as("Expected 404 for %s in prod profile", endpoint)
                    .isEqualTo(404);
            }

            for (String endpoint : DISABLED_DOC_ENDPOINTS) {
                HttpResponse<String> response = client.send(
                    HttpRequest.newBuilder(URI.create("http://localhost:" + port + endpoint)).GET().build(),
                    HttpResponse.BodyHandlers.ofString()
                );
                assertThat(response.statusCode())
                    .as("Expected 404 for %s in prod profile", endpoint)
                    .isEqualTo(404);
            }
        }
    }
}
