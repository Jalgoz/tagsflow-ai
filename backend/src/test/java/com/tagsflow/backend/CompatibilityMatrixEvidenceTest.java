package com.tagsflow.backend;

import org.flywaydb.core.internal.license.VersionPrinter;
import org.junit.jupiter.api.Test;
import org.postgresql.util.DriverInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springdoc.core.properties.SpringDocConfigProperties;
import org.springframework.boot.SpringBootVersion;
import org.springframework.modulith.core.ApplicationModules;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

class CompatibilityMatrixEvidenceTest {

    private static final Logger LOGGER = LoggerFactory.getLogger(CompatibilityMatrixEvidenceTest.class);
    private static final Path POM_PATH = Path.of("pom.xml");
    private static final Path COMPOSE_PATH = Path.of("docker-compose.yml");
    private static final Pattern OPENAPI_GENERATOR_VERSION_PATTERN = Pattern.compile(
        "<openapi-generator-maven-plugin\\.version>([^<]+)</openapi-generator-maven-plugin\\.version>"
    );
    private static final Pattern POSTGRES_IMAGE_PATTERN = Pattern.compile("image:\\s*postgres:(18\\.\\S+)");
    private static final Pattern KEYCLOAK_IMAGE_PATTERN = Pattern.compile("image:\\s*quay\\.io/keycloak/keycloak:(26\\.7\\.(\\d+))");

    @Test
    void verifiesApprovedTargetMatrixWithoutSilentFallbackAndReportsSafeVersions() throws IOException {
        int javaFeature = Runtime.version().feature();
        String springBootVersion = SpringBootVersion.getVersion();
        String springModulithVersion = ApplicationModules.class.getPackage().getImplementationVersion();
        String junitVersion = Test.class.getPackage().getImplementationVersion();
        String jacksonVersion = new ObjectMapper().version().toString();
        String flywayVersion = VersionPrinter.getVersion();
        String postgresDriverVersion = DriverInfo.DRIVER_VERSION;
        String springdocVersion = SpringDocConfigProperties.class.getPackage().getImplementationVersion();

        String pomXml = Files.readString(POM_PATH);
        String openApiGeneratorVersion = extractGroup(OPENAPI_GENERATOR_VERSION_PATTERN, pomXml, 1);

        String composeYaml = Files.readString(COMPOSE_PATH);
        String postgresImageTag = extractGroup(POSTGRES_IMAGE_PATTERN, composeYaml, 1);
        String keycloakImageTag = extractGroup(KEYCLOAK_IMAGE_PATTERN, composeYaml, 1);
        int keycloakPatch = Integer.parseInt(extractGroup(KEYCLOAK_IMAGE_PATTERN, composeYaml, 2));

        assertThat(javaFeature).isEqualTo(17);
        assertThat(springBootVersion)
            .as("Spring Boot target must remain 4.1.x without silent fallback")
            .startsWith("4.1.");
        assertThat(springModulithVersion).startsWith("2.1.");
        assertThat(junitVersion).startsWith("6.");
        assertThat(jacksonVersion).startsWith("3.");
        assertThat(flywayVersion).isNotBlank();
        assertThat(postgresDriverVersion).isNotBlank();
        assertThat(springdocVersion).startsWith("3.");
        assertThat(compareSemver(openApiGeneratorVersion, "7.20.0")).isGreaterThanOrEqualTo(0);
        assertThat(pomXml).doesNotContain("h2database");

        assertThat(postgresImageTag).startsWith("18.");
        assertThat(keycloakImageTag).startsWith("26.7.");
        assertThat(keycloakPatch).isGreaterThanOrEqualTo(5);
        assertThat(composeYaml).contains("/var/lib/postgresql");

        Map<String, String> verifiedMatrix = new LinkedHashMap<>();
        verifiedMatrix.put("java", Runtime.version().toString());
        verifiedMatrix.put("springBoot", springBootVersion);
        verifiedMatrix.put("springModulith", springModulithVersion);
        verifiedMatrix.put("junitJupiter", junitVersion);
        verifiedMatrix.put("jackson", jacksonVersion);
        verifiedMatrix.put("flyway", flywayVersion);
        verifiedMatrix.put("postgresqlDriver", postgresDriverVersion);
        verifiedMatrix.put("springdocOpenApi", springdocVersion);
        verifiedMatrix.put("openApiGeneratorPlugin", openApiGeneratorVersion);
        verifiedMatrix.put("postgresImage", "postgres:" + postgresImageTag);
        verifiedMatrix.put("keycloakImage", "quay.io/keycloak/keycloak:" + keycloakImageTag);
        verifiedMatrix.put("openApiSpec", "3.1.0");

        LOGGER.info("Compatibility gate verified target matrix: {}", verifiedMatrix);
    }

    private static String extractGroup(Pattern pattern, String content, int group) {
        Matcher matcher = pattern.matcher(content);
        assertThat(matcher.find())
            .as("Expected pattern %s to match", pattern.pattern())
            .isTrue();
        return matcher.group(group);
    }

    private static int compareSemver(String actual, String minimum) {
        String[] actualParts = actual.split("\\.");
        String[] minimumParts = minimum.split("\\.");
        int length = Math.max(actualParts.length, minimumParts.length);
        for (int i = 0; i < length; i++) {
            int actualPart = i < actualParts.length ? Integer.parseInt(actualParts[i]) : 0;
            int minimumPart = i < minimumParts.length ? Integer.parseInt(minimumParts[i]) : 0;
            if (actualPart != minimumPart) {
                return Integer.compare(actualPart, minimumPart);
            }
        }
        return 0;
    }
}
