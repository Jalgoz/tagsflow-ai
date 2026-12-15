package com.tagsflow.backend;

import com.tagsflow.compat.openapi.api.InternalCompatProbeApi;
import com.tagsflow.compat.openapi.model.CompatSampleDto;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = TestAutoConfigExclusions.EXCLUDE_PERSISTENCE_AUTO_CONFIG)
class OpenApi31Jackson3CompatTest {

    private static final Path GENERATED_SOURCES_ROOT = Path.of(
        "target", "generated-test-sources", "openapi-compat", "src", "main", "java"
    );
    private static final Path SRC_MAIN_ROOT = Path.of("src", "main");
    private static final String FORBIDDEN_BUSINESS_PREFIX = "/api/v1";

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void generatedCodeUsesJakartaWithoutJsonNullableAndRemainsIsolatedFromSrcMain() throws IOException {
        Path dtoSource = GENERATED_SOURCES_ROOT.resolve(
            Path.of("com", "tagsflow", "compat", "openapi", "model", "CompatSampleDto.java")
        );
        Path apiSource = GENERATED_SOURCES_ROOT.resolve(
            Path.of("com", "tagsflow", "compat", "openapi", "api", "InternalCompatProbeApi.java")
        );

        assertThat(dtoSource).isRegularFile();
        assertThat(apiSource).isRegularFile();

        String dtoContent = Files.readString(dtoSource);
        String apiContent = Files.readString(apiSource);

        assertThat(dtoContent)
            .contains("jakarta.validation.")
            .doesNotContain("javax.")
            .doesNotContain("JsonNullable");

        assertThat(apiContent)
            .contains("jakarta.validation.")
            .doesNotContain("javax.")
            .doesNotContain("JsonNullable");

        assertThat(InternalCompatProbeApi.PATH_GET_COMPAT_SAMPLE)
            .isEqualTo("/internal-compat-probe/sample")
            .doesNotStartWith(FORBIDDEN_BUSINESS_PREFIX);

        try (Stream<Path> mainFiles = Files.walk(SRC_MAIN_ROOT)) {
            List<Path> leakedGeneratedFiles = mainFiles
                .filter(Files::isRegularFile)
                .filter(path -> {
                    String normalized = path.toString().replace('\\', '/');
                    return normalized.contains("CompatSampleDto")
                        || normalized.contains("InternalCompatProbeApi")
                        || normalized.contains("openapi-compat");
                })
                .toList();

            assertThat(leakedGeneratedFiles).isEmpty();
        }
    }

    @Test
    void roundTripsOpenApi31TypesIncludingExplicitNullAndUtcThroughJackson3() {
        assertThat(objectMapper.version().getMajorVersion()).isEqualTo(3);

        UUID sampleId = UUID.fromString("11111111-2222-3333-4444-555555555555");
        LocalDate businessDate = LocalDate.of(2026, 12, 13);
        OffsetDateTime createdAtUtc = OffsetDateTime.of(2026, 12, 13, 14, 30, 45, 0, ZoneOffset.UTC);

        CompatSampleDto populated = new CompatSampleDto(
            sampleId,
            businessDate,
            createdAtUtc,
            CompatSampleDto.StatusEnum.READY
        ).optionalNote("compat-probe-note");

        String populatedJson = objectMapper.writeValueAsString(populated);
        JsonNode populatedTree = objectMapper.readTree(populatedJson);
        assertThat(populatedTree.path("id").asString()).isEqualTo(sampleId.toString());
        assertThat(populatedTree.path("businessDate").asString()).isEqualTo("2026-12-13");
        assertThat(populatedTree.path("createdAt").asString()).isEqualTo("2026-12-13T14:30:45Z");
        assertThat(populatedTree.path("status").asString()).isEqualTo("READY");
        assertThat(populatedTree.path("optionalNote").asString()).isEqualTo("compat-probe-note");

        CompatSampleDto roundTrippedPopulated = objectMapper.readValue(populatedJson, CompatSampleDto.class);
        assertThat(roundTrippedPopulated.getId()).isEqualTo(sampleId);
        assertThat(roundTrippedPopulated.getBusinessDate()).isEqualTo(businessDate);
        assertThat(roundTrippedPopulated.getCreatedAt().isEqual(createdAtUtc)).isTrue();
        assertThat(roundTrippedPopulated.getCreatedAt().getOffset()).isEqualTo(ZoneOffset.UTC);
        assertThat(roundTrippedPopulated.getStatus()).isEqualTo(CompatSampleDto.StatusEnum.READY);
        assertThat(roundTrippedPopulated.getOptionalNote()).isEqualTo("compat-probe-note");

        String explicitNullJson = """
            {
              "id": "11111111-2222-3333-4444-555555555555",
              "businessDate": "2026-12-13",
              "createdAt": "2026-12-13T14:30:45Z",
              "status": "PENDING",
              "optionalNote": null
            }
            """;

        CompatSampleDto deserializedNull = objectMapper.readValue(explicitNullJson, CompatSampleDto.class);
        assertThat(deserializedNull.getId()).isEqualTo(sampleId);
        assertThat(deserializedNull.getBusinessDate()).isEqualTo(businessDate);
        assertThat(deserializedNull.getCreatedAt().isEqual(createdAtUtc)).isTrue();
        assertThat(deserializedNull.getCreatedAt().getOffset()).isEqualTo(ZoneOffset.UTC);
        assertThat(deserializedNull.getStatus()).isEqualTo(CompatSampleDto.StatusEnum.PENDING);
        assertThat(deserializedNull.getOptionalNote()).isNull();

        String reserializedNullJson = objectMapper.writeValueAsString(deserializedNull);
        CompatSampleDto roundTrippedNull = objectMapper.readValue(reserializedNullJson, CompatSampleDto.class);
        assertThat(roundTrippedNull.getOptionalNote()).isNull();
        assertThat(roundTrippedNull.getStatus()).isEqualTo(CompatSampleDto.StatusEnum.PENDING);
    }
}
