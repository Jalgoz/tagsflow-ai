package com.tagsflow.backend.shared.error;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ApiErrorCodeTest {

    private static final Path CANONICAL_SPEC_PATH = Path.of(
        "src", "main", "resources", "openapi", "tagsflow-api-v1.yaml"
    );
    private static final String PROBLEM_URI_PREFIX = "urn:tagsflow:problem:";
    private static final String SHARED_ERROR_PACKAGE = "com.tagsflow.backend.shared.error";

    @Test
    void definesAllSixteenCodesWithValidHttpStatusSafeTitlesAndUniqueProblemUris() {
        ApiErrorCode[] values = ApiErrorCode.values();
        assertThat(values).hasSize(16);

        Set<URI> uniqueUris = Arrays.stream(values)
            .map(ApiErrorCode::typeUri)
            .collect(Collectors.toSet());
        assertThat(uniqueUris).hasSize(values.length);

        for (ApiErrorCode code : values) {
            assertThat(code.httpStatus())
                .as("HTTP status for %s must be 4xx or 5xx", code.name())
                .isBetween(400, 599);
            assertThat(code.defaultTitle())
                .as("Default title for %s must not be blank", code.name())
                .isNotBlank();
            assertThat(code.typeUri().toString())
                .as("Problem type URI for %s must use urn:tagsflow:problem:<slug>", code.name())
                .startsWith(PROBLEM_URI_PREFIX);
            assertThat(code.typeUri().toString().substring(PROBLEM_URI_PREFIX.length()))
                .matches("[a-z0-9]+(?:-[a-z0-9]+)*");
        }

        assertThat(ApiErrorCode.VALIDATION_ERROR.httpStatus()).isEqualTo(400);
        assertThat(ApiErrorCode.MALFORMED_REQUEST.httpStatus()).isEqualTo(400);
        assertThat(ApiErrorCode.UNAUTHENTICATED.httpStatus()).isEqualTo(401);
        assertThat(ApiErrorCode.FORBIDDEN.httpStatus()).isEqualTo(403);
        assertThat(ApiErrorCode.RESOURCE_NOT_FOUND.httpStatus()).isEqualTo(404);
        assertThat(ApiErrorCode.METHOD_NOT_ALLOWED.httpStatus()).isEqualTo(405);
        assertThat(ApiErrorCode.RESOURCE_VERSION_CONFLICT.httpStatus()).isEqualTo(409);
        assertThat(ApiErrorCode.WORKSPACE_CAPACITY_EXCEEDED.httpStatus()).isEqualTo(409);
        assertThat(ApiErrorCode.IDEMPOTENCY_KEY_CONFLICT.httpStatus()).isEqualTo(409);
        assertThat(ApiErrorCode.CONFLICT.httpStatus()).isEqualTo(409);
        assertThat(ApiErrorCode.UNSUPPORTED_MEDIA_TYPE.httpStatus()).isEqualTo(415);
        assertThat(ApiErrorCode.BUSINESS_RULE_VIOLATION.httpStatus()).isEqualTo(422);
        assertThat(ApiErrorCode.RATE_LIMIT_EXCEEDED.httpStatus()).isEqualTo(429);
        assertThat(ApiErrorCode.INTERNAL_SERVER_ERROR.httpStatus()).isEqualTo(500);
        assertThat(ApiErrorCode.PROVIDER_NOT_IMPLEMENTED.httpStatus()).isEqualTo(501);
        assertThat(ApiErrorCode.UPSTREAM_SERVICE_ERROR.httpStatus()).isEqualTo(502);
    }

    @Test
    void staysInExactOneToOneSyncWithCanonicalOpenApiContract() throws IOException {
        List<String> openApiCodes = loadOpenApiErrorCodes();
        List<String> javaCodes = Arrays.stream(ApiErrorCode.values())
            .map(Enum::name)
            .toList();

        assertThat(javaCodes)
            .as("Java ApiErrorCode enum must match canonical OpenAPI components.schemas.ApiErrorCode.enum 1:1")
            .containsExactlyInAnyOrderElementsOf(openApiCodes);
        assertThat(javaCodes).hasSize(openApiCodes.size());
    }

    @Test
    void fieldViolationRejectsNullOrBlankFieldAndMessageAndAllowsOptionalCode() {
        assertThatThrownBy(() -> new FieldViolation(null, "must not be blank", "NotBlank"))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new FieldViolation("   ", "must not be blank", "NotBlank"))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new FieldViolation("title", null, "NotBlank"))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new FieldViolation("title", "   ", "NotBlank"))
            .isInstanceOf(IllegalArgumentException.class);

        FieldViolation withCode = new FieldViolation("dueDate", "must be on or after startDate", "DATE_RANGE");
        assertThat(withCode.field()).isEqualTo("dueDate");
        assertThat(withCode.message()).isEqualTo("must be on or after startDate");
        assertThat(withCode.code()).isEqualTo("DATE_RANGE");

        FieldViolation withoutCode = new FieldViolation("title", "must not be blank");
        assertThat(withoutCode.code()).isNull();

        FieldViolation blankCode = new FieldViolation("title", "must not be blank", "   ");
        assertThat(blankCode.code()).isNull();
    }

    @Test
    void tagsflowExceptionPreservesImmutabilityAndMapsAllStaticFactories() {
        List<FieldViolation> mutableViolations = new ArrayList<>();
        mutableViolations.add(new FieldViolation("dueDate", "dueDate must be on or after startDate", "DATE_RANGE"));

        TagsflowException domainValidation = TagsflowException.domainValidation(
            "Invalid date range.",
            mutableViolations
        );
        mutableViolations.add(new FieldViolation("title", "should not leak into exception", "EXTRA"));

        assertThat(domainValidation.getErrorCode()).isEqualTo(ApiErrorCode.BUSINESS_RULE_VIOLATION);
        assertThat(domainValidation.getSafeDetail()).isEqualTo("Invalid date range.");
        assertThat(domainValidation.getFieldErrors()).hasSize(1);
        assertThatThrownBy(() -> domainValidation.getFieldErrors().add(new FieldViolation("x", "y")))
            .isInstanceOf(UnsupportedOperationException.class);

        assertThat(TagsflowException.domainValidation("Business rule broken.").getErrorCode())
            .isEqualTo(ApiErrorCode.BUSINESS_RULE_VIOLATION);
        assertThat(TagsflowException.domainValidation("Business rule broken.").getFieldErrors())
            .isEmpty();

        assertFactory(TagsflowException.notFound("Resource not found."), ApiErrorCode.RESOURCE_NOT_FOUND);
        assertFactory(TagsflowException.forbidden("Access denied."), ApiErrorCode.FORBIDDEN);
        assertFactory(TagsflowException.unauthenticated("Session required."), ApiErrorCode.UNAUTHENTICATED);
        assertFactory(TagsflowException.versionConflict("Stale resource version."), ApiErrorCode.RESOURCE_VERSION_CONFLICT);
        assertFactory(TagsflowException.workspaceCapacityExceeded("Workspace member limit reached."), ApiErrorCode.WORKSPACE_CAPACITY_EXCEEDED);
        assertFactory(TagsflowException.idempotencyKeyConflict("Idempotency key already used."), ApiErrorCode.IDEMPOTENCY_KEY_CONFLICT);
        assertFactory(TagsflowException.conflict("State conflict."), ApiErrorCode.CONFLICT);
        assertFactory(TagsflowException.rateLimitExceeded("Too many requests."), ApiErrorCode.RATE_LIMIT_EXCEEDED);
        assertFactory(TagsflowException.providerNotImplemented("Provider not supported in MVP."), ApiErrorCode.PROVIDER_NOT_IMPLEMENTED);

        IllegalStateException cause = new IllegalStateException("upstream timeout");
        TagsflowException upstreamWithCause = TagsflowException.upstreamError("Upstream unavailable.", cause);
        assertFactory(upstreamWithCause, ApiErrorCode.UPSTREAM_SERVICE_ERROR);
        assertThat(upstreamWithCause.getCause()).isSameAs(cause);
        assertFactory(TagsflowException.upstreamError("Upstream unavailable."), ApiErrorCode.UPSTREAM_SERVICE_ERROR);

        TagsflowException blankDetailFallback = TagsflowException.notFound("   ");
        assertThat(blankDetailFallback.getSafeDetail()).isEqualTo(ApiErrorCode.RESOURCE_NOT_FOUND.defaultTitle());

        assertThatThrownBy(() -> new TagsflowException(null, "detail"))
            .isInstanceOf(NullPointerException.class);
    }

    @Test
    void sharedErrorPackageRemainsPureJavaWithoutFrameworkDependencies() {
        JavaClasses classes = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages(SHARED_ERROR_PACKAGE);

        assertThat(classes).isNotEmpty();

        noClasses()
            .that().resideInAPackage(SHARED_ERROR_PACKAGE + "..")
            .should().dependOnClassesThat().resideInAnyPackage(
                "org.springframework..",
                "jakarta.servlet..",
                "jakarta.persistence..",
                "tools.jackson..",
                "com.fasterxml.jackson.."
            )
            .because("shared.error primitives must remain 100% pure Java so domain and application layers can throw them")
            .check(classes);
    }

    private static void assertFactory(TagsflowException exception, ApiErrorCode expectedCode) {
        assertThat(exception.getErrorCode()).isEqualTo(expectedCode);
        assertThat(exception.getSafeDetail()).isNotBlank();
        assertThat(exception.getFieldErrors()).isEmpty();
    }

    @SuppressWarnings("unchecked")
    private static List<String> loadOpenApiErrorCodes() throws IOException {
        assertThat(CANONICAL_SPEC_PATH).isRegularFile();
        Map<String, Object> spec = (Map<String, Object>) new Yaml().load(Files.readString(CANONICAL_SPEC_PATH));
        Map<String, Object> components = (Map<String, Object>) spec.get("components");
        Map<String, Object> schemas = (Map<String, Object>) components.get("schemas");
        Map<String, Object> apiErrorCodeSchema = (Map<String, Object>) schemas.get("ApiErrorCode");
        return (List<String>) apiErrorCodeSchema.get("enum");
    }
}
