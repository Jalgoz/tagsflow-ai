package com.tagsflow.backend;

import com.tagsflow.backend.shared.contract.model.AiProviderType;
import com.tagsflow.backend.shared.contract.model.ApiErrorCode;
import com.tagsflow.backend.shared.contract.model.ExpectedVersion;
import com.tagsflow.backend.shared.contract.model.Priority;
import com.tagsflow.backend.shared.contract.model.ProblemDetail;
import com.tagsflow.backend.shared.contract.model.ProblemFieldError;
import com.tagsflow.backend.shared.contract.model.ProjectStatus;
import com.tagsflow.backend.shared.contract.model.VersionedResource;
import com.tagsflow.backend.shared.contract.model.WorkItemStatus;
import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CanonicalOpenApiContractTest {

    private static final Path CANONICAL_SPEC_PATH = Path.of(
        "src", "main", "resources", "openapi", "tagsflow-api-v1.yaml"
    );
    private static final Path GENERATED_MODEL_DIR = Path.of(
        "target", "generated-sources", "openapi", "src", "main", "java",
        "com", "tagsflow", "backend", "shared", "contract", "model"
    );
    private static final Path COMMITTED_MODEL_DIR = Path.of(
        "src", "main", "java", "com", "tagsflow", "backend", "shared", "contract", "model"
    );

    private static final List<String> EXPECTED_GENERATED_MODELS = List.of(
        "AiProviderType.java",
        "ApiErrorCode.java",
        "ExpectedVersion.java",
        "Priority.java",
        "ProblemDetail.java",
        "ProblemFieldError.java",
        "ProjectStatus.java",
        "VersionedResource.java",
        "WorkItemStatus.java"
    );

    private static final List<String> VALIDATED_DTO_MODELS = List.of(
        "ExpectedVersion.java",
        "ProblemDetail.java",
        "ProblemFieldError.java",
        "VersionedResource.java"
    );

    private static final String PROBLEM_MEDIA_TYPE = "application/problem+json";
    private static final String PROBLEM_DETAIL_REF = "#/components/schemas/ProblemDetail";
    private static final String CORRELATION_HEADER_NAME = "X-Correlation-Id";
    private static final String CORRELATION_HEADER_REF = "#/components/headers/X-Correlation-Id";

    private static final List<String> REQUIRED_SCHEMAS = List.of(
        "ProblemDetail",
        "ProblemFieldError",
        "ApiErrorCode",
        "Uuid",
        "UtcTimestamp",
        "BusinessDate",
        "ProjectStatus",
        "WorkItemStatus",
        "Priority",
        "AiProviderType",
        "VersionedResource",
        "ExpectedVersion"
    );

    private static final List<String> REQUIRED_API_ERROR_CODES = List.of(
        "VALIDATION_ERROR",
        "MALFORMED_REQUEST",
        "UNAUTHENTICATED",
        "FORBIDDEN",
        "RESOURCE_NOT_FOUND",
        "METHOD_NOT_ALLOWED",
        "RESOURCE_VERSION_CONFLICT",
        "WORKSPACE_CAPACITY_EXCEEDED",
        "IDEMPOTENCY_KEY_CONFLICT",
        "CONFLICT",
        "UNSUPPORTED_MEDIA_TYPE",
        "BUSINESS_RULE_VIOLATION",
        "RATE_LIMIT_EXCEEDED",
        "INTERNAL_SERVER_ERROR",
        "PROVIDER_NOT_IMPLEMENTED",
        "UPSTREAM_SERVICE_ERROR"
    );

    private static final List<String> REQUIRED_PROBLEM_RESPONSES = List.of(
        "BadRequestProblem",
        "UnauthorizedProblem",
        "ForbiddenProblem",
        "NotFoundProblem",
        "MethodNotAllowedProblem",
        "ConflictProblem",
        "UnsupportedMediaTypeProblem",
        "UnprocessableEntityProblem",
        "TooManyRequestsProblem",
        "InternalServerErrorProblem",
        "NotImplementedProblem",
        "BadGatewayProblem"
    );

    private static final List<String> FORBIDDEN_PATTERNS = List.of(
        "gsk_",
        "Bearer ",
        "JSESSIONID",
        "password",
        "client_secret",
        "@Entity",
        "CREATE TABLE",
        "flyway_schema_history"
    );

    @Test
    void declaresOpenApi31MetadataServerBasePathAndEmptyPaths() throws IOException {
        Map<String, Object> spec = loadSpec();

        assertThat(spec.get("openapi")).isInstanceOf(String.class);
        assertThat((String) spec.get("openapi")).startsWith("3.1.");

        Map<String, Object> info = asMap(spec.get("info"));
        assertThat(info.get("title")).isEqualTo("TagsFlow AI Cloud API");
        assertThat(info.get("version")).isEqualTo("1.0.0");

        List<Map<String, Object>> servers = asMapList(spec.get("servers"));
        assertThat(servers).isNotEmpty();
        assertThat(servers.get(0).get("url")).isEqualTo("/api/v1");

        Map<String, Object> paths = asMap(spec.get("paths"));
        assertThat(paths)
            .as("Phase 3 canonical contract must not declare premature /api/v1 business endpoints")
            .isEmpty();
    }

    @Test
    void definesRequiredSchemasHeadersParametersAndRfc9457Responses() throws IOException {
        Map<String, Object> spec = loadSpec();
        Map<String, Object> components = asMap(spec.get("components"));

        Map<String, Object> schemas = asMap(components.get("schemas"));
        assertThat(schemas.keySet()).containsAll(REQUIRED_SCHEMAS);

        Map<String, Object> problemDetail = asMap(schemas.get("ProblemDetail"));
        Map<String, Object> problemProperties = asMap(problemDetail.get("properties"));
        assertThat(problemProperties.keySet()).contains(
            "type", "title", "status", "detail", "instance", "code", "correlationId", "fieldErrors"
        );

        Map<String, Object> apiErrorCode = asMap(schemas.get("ApiErrorCode"));
        assertThat(asStringList(apiErrorCode.get("enum")))
            .containsExactlyInAnyOrderElementsOf(REQUIRED_API_ERROR_CODES);

        assertPrimitiveFormat(schemas, "Uuid", "string", "uuid");
        assertPrimitiveFormat(schemas, "UtcTimestamp", "string", "date-time");
        assertPrimitiveFormat(schemas, "BusinessDate", "string", "date");

        Map<String, Object> versionedResourceProps = asMap(asMap(schemas.get("VersionedResource")).get("properties"));
        assertThat(versionedResourceProps).containsKey("version");
        Map<String, Object> expectedVersionProps = asMap(asMap(schemas.get("ExpectedVersion")).get("properties"));
        assertThat(expectedVersionProps).containsKey("expectedVersion");

        Map<String, Object> headers = asMap(components.get("headers"));
        assertThat(headers).containsKey(CORRELATION_HEADER_NAME);

        Map<String, Object> parameters = asMap(components.get("parameters"));
        assertThat(parameters).containsKey("IdempotencyKeyHeader");
        Map<String, Object> idempotencyParam = asMap(parameters.get("IdempotencyKeyHeader"));
        assertThat(idempotencyParam.get("name")).isEqualTo("Idempotency-Key");
        assertThat(idempotencyParam.get("in")).isEqualTo("header");

        Map<String, Object> responses = asMap(components.get("responses"));
        assertThat(responses.keySet()).containsAll(REQUIRED_PROBLEM_RESPONSES);
        for (String responseName : REQUIRED_PROBLEM_RESPONSES) {
            Map<String, Object> response = asMap(responses.get(responseName));
            Map<String, Object> responseHeaders = asMap(response.get("headers"));
            assertThat(asMap(responseHeaders.get(CORRELATION_HEADER_NAME)).get("$ref"))
                .isEqualTo(CORRELATION_HEADER_REF);

            Map<String, Object> content = asMap(response.get("content"));
            assertThat(content).containsKey(PROBLEM_MEDIA_TYPE);
            Map<String, Object> problemContent = asMap(content.get(PROBLEM_MEDIA_TYPE));
            assertThat(asMap(problemContent.get("schema")).get("$ref")).isEqualTo(PROBLEM_DETAIL_REF);
        }

        Map<String, Object> methodNotAllowedResponse = asMap(responses.get("MethodNotAllowedProblem"));
        Map<String, Object> methodNotAllowedHeaders = asMap(methodNotAllowedResponse.get("headers"));
        assertThat(methodNotAllowedHeaders).containsKey("Allow");
        Map<String, Object> allowHeader = asMap(methodNotAllowedHeaders.get("Allow"));
        assertThat(asMap(allowHeader.get("schema")).get("type")).isEqualTo("string");
    }

    @Test
    void definesClosedDomainEnumerations() throws IOException {
        Map<String, Object> schemas = asMap(asMap(loadSpec().get("components")).get("schemas"));

        assertThat(asStringList(asMap(schemas.get("ProjectStatus")).get("enum")))
            .containsExactly("active", "paused", "completed");
        assertThat(asStringList(asMap(schemas.get("WorkItemStatus")).get("enum")))
            .containsExactly("backlog", "todo", "in_progress", "blocked", "review", "done");
        assertThat(asStringList(asMap(schemas.get("Priority")).get("enum")))
            .containsExactly("low", "medium", "high", "urgent");
        assertThat(asStringList(asMap(schemas.get("AiProviderType")).get("enum")))
            .containsExactly("groq", "openai", "anthropic");
    }

    @Test
    void containsZeroSecretsOrInternalPersistenceLeaks() throws IOException {
        assertThat(CANONICAL_SPEC_PATH).isRegularFile();
        String rawYaml = Files.readString(CANONICAL_SPEC_PATH);

        assertThat(rawYaml)
            .as("Canonical OpenAPI YAML must use LF line endings")
            .doesNotContain("\r");

        for (String forbidden : FORBIDDEN_PATTERNS) {
            assertThat(rawYaml)
                .as("Canonical OpenAPI contract must not contain forbidden pattern: %s", forbidden)
                .doesNotContain(forbidden);
        }
    }

    @Test
    void generatedModelsUseJakartaValidationWithoutJavaxOrJsonNullableAndStayOutOfSrcMain() throws IOException {
        assertThat(COMMITTED_MODEL_DIR)
            .as("Generated OpenAPI DTOs must stay in target/generated-sources and never be committed under src/main")
            .doesNotExist();

        for (String modelFileName : EXPECTED_GENERATED_MODELS) {
            Path modelFile = GENERATED_MODEL_DIR.resolve(modelFileName);
            assertThat(modelFile).isRegularFile();
            String source = Files.readString(modelFile);
            assertThat(source)
                .doesNotContain("javax.")
                .doesNotContain("JsonNullable");

            if (VALIDATED_DTO_MODELS.contains(modelFileName)) {
                assertThat(source).contains("jakarta.validation.");
            }
        }
    }

    @Test
    void serializesAndDeserializesGeneratedDtosAndTemporalPrimitivesWithJackson3() {
        ObjectMapper objectMapper = JsonMapper.builder().build();
        assertThat(objectMapper.version().getMajorVersion()).isEqualTo(3);

        ProblemFieldError fieldError = new ProblemFieldError("title", "must not be blank").code("NotBlank");
        ProblemDetail problem = new ProblemDetail(
            URI.create("urn:tagsflow:problem:validation-error"),
            "Validation Failed",
            400,
            "One or more fields are invalid.",
            ApiErrorCode.VALIDATION_ERROR,
            "corr-12345"
        )
            .instance("/api/v1/projects")
            .fieldErrors(List.of(fieldError));

        String problemJson = objectMapper.writeValueAsString(problem);
        JsonNode problemTree = objectMapper.readTree(problemJson);
        assertThat(problemTree.path("type").asString()).isEqualTo("urn:tagsflow:problem:validation-error");
        assertThat(problemTree.path("status").asInt()).isEqualTo(400);
        assertThat(problemTree.path("code").asString()).isEqualTo("VALIDATION_ERROR");
        assertThat(problemTree.path("correlationId").asString()).isEqualTo("corr-12345");
        assertThat(problemTree.path("fieldErrors").get(0).path("field").asString()).isEqualTo("title");

        ProblemDetail roundTrippedProblem = objectMapper.readValue(problemJson, ProblemDetail.class);
        assertThat(roundTrippedProblem).isEqualTo(problem);

        VersionedResource versioned = new VersionedResource(3L);
        assertThat(objectMapper.readValue(objectMapper.writeValueAsString(versioned), VersionedResource.class))
            .isEqualTo(versioned);

        ExpectedVersion expectedVersion = new ExpectedVersion(3L);
        assertThat(objectMapper.readValue(objectMapper.writeValueAsString(expectedVersion), ExpectedVersion.class))
            .isEqualTo(expectedVersion);

        assertThat(objectMapper.writeValueAsString(ProjectStatus.ACTIVE)).isEqualTo("\"active\"");
        assertThat(objectMapper.readValue("\"paused\"", ProjectStatus.class)).isEqualTo(ProjectStatus.PAUSED);

        assertThat(objectMapper.writeValueAsString(WorkItemStatus.IN_PROGRESS)).isEqualTo("\"in_progress\"");
        assertThat(objectMapper.readValue("\"blocked\"", WorkItemStatus.class)).isEqualTo(WorkItemStatus.BLOCKED);

        assertThat(objectMapper.writeValueAsString(Priority.URGENT)).isEqualTo("\"urgent\"");
        assertThat(objectMapper.readValue("\"low\"", Priority.class)).isEqualTo(Priority.LOW);

        assertThat(objectMapper.writeValueAsString(AiProviderType.GROQ)).isEqualTo("\"groq\"");
        assertThat(objectMapper.readValue("\"openai\"", AiProviderType.class)).isEqualTo(AiProviderType.OPENAI);
        assertThatThrownBy(() -> objectMapper.readValue("\"unsupported_vendor\"", AiProviderType.class))
            .isInstanceOf(RuntimeException.class);

        LocalDate businessDate = LocalDate.of(2026, 12, 15);
        String businessDateJson = objectMapper.writeValueAsString(businessDate);
        assertThat(businessDateJson).isEqualTo("\"2026-12-15\"");
        assertThat(objectMapper.readValue(businessDateJson, LocalDate.class)).isEqualTo(businessDate);

        OffsetDateTime utcTimestamp = OffsetDateTime.of(2026, 12, 15, 21, 30, 0, 0, ZoneOffset.UTC);
        String utcTimestampJson = objectMapper.writeValueAsString(utcTimestamp);
        assertThat(utcTimestampJson).isEqualTo("\"2026-12-15T21:30:00Z\"");
        assertThat(objectMapper.readValue(utcTimestampJson, OffsetDateTime.class).isEqual(utcTimestamp)).isTrue();
    }

    private static Map<String, Object> loadSpec() throws IOException {
        assertThat(CANONICAL_SPEC_PATH)
            .as("Canonical OpenAPI 3.1 contract must exist at %s", CANONICAL_SPEC_PATH)
            .isRegularFile();
        String content = Files.readString(CANONICAL_SPEC_PATH);
        Object parsed = new Yaml().load(content);
        return asMap(parsed);
    }

    private static void assertPrimitiveFormat(
        Map<String, Object> schemas,
        String schemaName,
        String expectedType,
        String expectedFormat
    ) {
        Map<String, Object> schema = asMap(schemas.get(schemaName));
        assertThat(schema.get("type")).isEqualTo(expectedType);
        assertThat(schema.get("format")).isEqualTo(expectedFormat);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> asMap(Object value) {
        assertThat(value).isInstanceOf(Map.class);
        return (Map<String, Object>) value;
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> asMapList(Object value) {
        assertThat(value).isInstanceOf(List.class);
        return (List<Map<String, Object>>) value;
    }

    @SuppressWarnings("unchecked")
    private static List<String> asStringList(Object value) {
        assertThat(value).isInstanceOf(List.class);
        return (List<String>) value;
    }
}
