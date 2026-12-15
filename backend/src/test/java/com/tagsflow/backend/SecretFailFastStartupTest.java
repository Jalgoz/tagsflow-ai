package com.tagsflow.backend;

import com.tagsflow.backend.configuration.FoundationSecurityProperties;
import com.tagsflow.backend.configuration.MissingRequiredSecretException;
import com.tagsflow.backend.configuration.MissingRequiredSecretFailureAnalyzer;
import com.tagsflow.backend.configuration.RequiredSecretsValidator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.diagnostics.FailureAnalysis;
import org.springframework.boot.diagnostics.FailureAnalyzer;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.PropertiesLoaderUtils;
import org.springframework.mock.env.MockEnvironment;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.catchThrowable;

@ExtendWith(OutputCaptureExtension.class)
class SecretFailFastStartupTest {

    private static final String STRICT_SECRETS_PROPERTY = FoundationSecurityProperties.PREFIX + ".strict-secrets";

    @Test
    void registersMissingRequiredSecretFailureAnalyzerInSpringFactories() throws IOException {
        Properties factories = PropertiesLoaderUtils.loadProperties(
            new ClassPathResource("META-INF/spring.factories")
        );

        assertThat(factories.getProperty(FailureAnalyzer.class.getName()))
            .contains(MissingRequiredSecretFailureAnalyzer.class.getName());
    }

    @Test
    void abortsProdStartupWhenRequiredSecretIsMissingAndReportsOnlyMissingKey() {
        Throwable failure = catchThrowable(() ->
            new SpringApplicationBuilder(TagsflowBackendApplication.class)
                .web(WebApplicationType.NONE)
                .profiles("prod")
                .properties(
                    TestAutoConfigExclusions.EXCLUDE_PERSISTENCE_AUTO_CONFIG,
                    "spring.main.banner-mode=off",
                    "DB_PASSWORD=valid-test-db-secret",
                    "SESSION_SECRET=valid-test-session-secret",
                    "KEYCLOAK_CLIENT_SECRET=valid-test-keycloak-secret",
                    "ENCRYPTION_MASTER_KEY="
                )
                .run()
                .close()
        );

        assertThat(failure).isInstanceOf(MissingRequiredSecretException.class);

        MissingRequiredSecretFailureAnalyzer analyzer = new MissingRequiredSecretFailureAnalyzer();
        FailureAnalysis analysis = analyzer.analyze(failure);

        assertThat(analysis).isNotNull();
        assertThat(analysis.getDescription())
            .contains("tagsflow.security.encryption-master-key")
            .doesNotContain("tagsflow.security.database-password")
            .doesNotContain("tagsflow.security.session-secret")
            .doesNotContain("tagsflow.security.keycloak-client-secret");
        assertThat(analysis.getAction())
            .isNotBlank()
            .contains("environment variables");
    }

    @Test
    void requiresSecretsWhenProdIsActiveRegardlessOfConfigurationPrecedence() {
        String fixtureValue = "diagnostic-fixture-value";
        MockEnvironment env = new MockEnvironment()
            .withProperty(STRICT_SECRETS_PROPERTY, "true")
            .withProperty(FoundationSecurityProperties.DATABASE_PASSWORD_PROPERTY, fixtureValue)
            .withProperty(FoundationSecurityProperties.SESSION_SECRET_PROPERTY, fixtureValue)
            .withProperty(FoundationSecurityProperties.KEYCLOAK_CLIENT_SECRET_PROPERTY, fixtureValue);
        env.setActiveProfiles("prod", "local");
        env.getPropertySources().addFirst(
            new MapPropertySource("explicitPreferences", Map.of(STRICT_SECRETS_PROPERTY, "false"))
        );

        Throwable failure = catchThrowable(() -> new RequiredSecretsValidator().validate(env));

        assertThat(failure).isInstanceOfSatisfying(MissingRequiredSecretException.class, cause ->
            assertThat(cause.getMissingPropertyKeys())
                .containsExactly(FoundationSecurityProperties.ENCRYPTION_MASTER_KEY_PROPERTY)
        );
        FailureAnalysis analysis = new MissingRequiredSecretFailureAnalyzer().analyze(failure);
        assertThat(analysis).isNotNull();
        assertThat(analysis.getDescription())
            .contains(FoundationSecurityProperties.ENCRYPTION_MASTER_KEY_PROPERTY)
            .doesNotContain(fixtureValue);
        assertThat(analysis.getAction()).doesNotContain(fixtureValue);
        assertThat(failure).hasMessageNotContaining(fixtureValue);
    }

    @Test
    void requiresSecretsWhenProdIsTheEffectiveDefaultProfile() {
        MockEnvironment env = new MockEnvironment().withProperty(STRICT_SECRETS_PROPERTY, "false");
        env.setDefaultProfiles("prod");

        assertThat(catchThrowable(() -> new RequiredSecretsValidator().validate(env)))
            .isInstanceOfSatisfying(MissingRequiredSecretException.class, cause ->
                assertThat(cause.getMissingPropertyKeys())
                    .contains(FoundationSecurityProperties.ENCRYPTION_MASTER_KEY_PROPERTY)
            );
    }

    @Test
    void usesTheOptInSettingOutsideProduction() {
        MockEnvironment env = new MockEnvironment().withProperty(STRICT_SECRETS_PROPERTY, "false");
        env.setDefaultProfiles("prod");
        env.setActiveProfiles("local");
        RequiredSecretsValidator validator = new RequiredSecretsValidator();

        assertThatCode(() -> validator.validate(env)).doesNotThrowAnyException();

        env.setProperty(STRICT_SECRETS_PROPERTY, "true");

        assertThat(catchThrowable(() -> validator.validate(env)))
            .isInstanceOfSatisfying(MissingRequiredSecretException.class, cause ->
                assertThat(cause.getMissingPropertyKeys())
                    .contains(FoundationSecurityProperties.ENCRYPTION_MASTER_KEY_PROPERTY)
            );
    }

    @Test
    void rejectsBlankAndWhitespaceOnlySecretsInProdProfile() {
        Throwable failure = catchThrowable(() ->
            new SpringApplicationBuilder(TagsflowBackendApplication.class)
                .web(WebApplicationType.NONE)
                .profiles("prod")
                .properties(
                    TestAutoConfigExclusions.EXCLUDE_PERSISTENCE_AUTO_CONFIG,
                    "spring.main.banner-mode=off",
                    "DB_PASSWORD=",
                    "SESSION_SECRET=   ",
                    "ENCRYPTION_MASTER_KEY=valid-test-master-key",
                    "KEYCLOAK_CLIENT_SECRET=valid-test-keycloak-secret"
                )
                .run()
                .close()
        );

        assertThat(failure).isInstanceOf(MissingRequiredSecretException.class);

        MissingRequiredSecretFailureAnalyzer analyzer = new MissingRequiredSecretFailureAnalyzer();
        FailureAnalysis analysis = analyzer.analyze(failure);

        assertThat(analysis).isNotNull();
        assertThat(analysis.getDescription())
            .contains("tagsflow.security.database-password")
            .contains("tagsflow.security.session-secret")
            .doesNotContain("tagsflow.security.encryption-master-key")
            .doesNotContain("tagsflow.security.keycloak-client-secret");
    }

    @Test
    void neverLeaksOtherConfiguredSecretValuesInDiagnosticsLogsOrToString(CapturedOutput output) {
        String sentinelDbSecret = "SENTINEL_SECRET_VALUE_98765";
        String sentinelGroqLikeSecret = "gsk_sentinel_key_12345";
        String sentinelKeycloakSecret = "SENTINEL_KEYCLOAK_SECRET_54321";

        Throwable failure = catchThrowable(() ->
            new SpringApplicationBuilder(TagsflowBackendApplication.class)
                .web(WebApplicationType.NONE)
                .profiles("prod")
                .properties(
                    TestAutoConfigExclusions.EXCLUDE_PERSISTENCE_AUTO_CONFIG,
                    "spring.main.banner-mode=off",
                    "DB_PASSWORD=" + sentinelDbSecret,
                    "SESSION_SECRET=" + sentinelGroqLikeSecret,
                    "KEYCLOAK_CLIENT_SECRET=" + sentinelKeycloakSecret,
                    "ENCRYPTION_MASTER_KEY="
                )
                .run()
                .close()
        );

        assertThat(failure).isNotNull();
        MissingRequiredSecretFailureAnalyzer analyzer = new MissingRequiredSecretFailureAnalyzer();
        FailureAnalysis analysis = analyzer.analyze(failure);
        assertThat(analysis).isNotNull();

        StringBuilder fullExceptionText = new StringBuilder();
        Throwable cursor = failure;
        while (cursor != null) {
            fullExceptionText.append(cursor.getClass().getName())
                .append(": ")
                .append(cursor.getMessage())
                .append('\n');
            cursor = cursor.getCause();
        }

        String capturedLogs = output.getAll();

        FoundationSecurityProperties properties = new FoundationSecurityProperties(
            true,
            sentinelDbSecret,
            sentinelGroqLikeSecret,
            "SENTINEL_MASTER_KEY_00000",
            sentinelKeycloakSecret
        );
        String renderedProperties = properties.toString();

        for (String sentinel : List.of(
            sentinelDbSecret,
            sentinelGroqLikeSecret,
            sentinelKeycloakSecret,
            "SENTINEL_MASTER_KEY_00000"
        )) {
            assertThat(analysis.getDescription()).doesNotContain(sentinel);
            assertThat(analysis.getAction()).doesNotContain(sentinel);
            assertThat(fullExceptionText.toString()).doesNotContain(sentinel);
            assertThat(capturedLogs).doesNotContain(sentinel);
            assertThat(renderedProperties).doesNotContain(sentinel);
        }
        assertThat(capturedLogs)
            .contains("tagsflow.security.encryption-master-key")
            .contains("Application startup aborted because required secret configuration property(s)");
        assertThat(renderedProperties).contains("[REDACTED]");
    }

    @Test
    void envExampleUsesNonSecretPlaceholdersAndGitignoreExcludesEnv() throws IOException {
        Path envExamplePath = Path.of(".env.example");
        Path gitignorePath = Path.of(".gitignore");

        assertThat(envExamplePath)
            .as("backend/.env.example must exist with non-secret local placeholders")
            .exists();

        String envExample = Files.readString(envExamplePath);
        assertThat(envExample)
            .contains("POSTGRES_DB=tagsflow")
            .contains("KEYCLOAK_DB=keycloak")
            .contains("POSTGRES_USER=")
            .contains("POSTGRES_PASSWORD=change-me-")
            .contains("POSTGRES_PORT=5432")
            .contains("KEYCLOAK_PORT=8180")
            .contains("KC_BOOTSTRAP_ADMIN_USERNAME=")
            .contains("KC_BOOTSTRAP_ADMIN_PASSWORD=change-me-")
            .contains("BACKEND_PORT=8080")
            .contains("SESSION_SECRET=change-me-")
            .contains("ENCRYPTION_MASTER_KEY=change-me-")
            .contains("KEYCLOAK_CLIENT_SECRET=change-me-")
            .doesNotContain("gsk_");

        String gitignore = Files.readString(gitignorePath);
        assertThat(gitignore.lines().map(String::trim))
            .contains(".env");

        for (String yamlFile : List.of(
            "application.yml",
            "application-local.yml",
            "application-compat.yml",
            "application-prod.yml"
        )) {
            Path yamlPath = Path.of("src", "main", "resources", yamlFile);
            assertThat(yamlPath).exists();
            String yamlContent = Files.readString(yamlPath);
            assertThat(yamlContent)
                .as("Profile file %s must not contain real API keys or embedded placeholder passwords", yamlFile)
                .doesNotContain("gsk_")
                .doesNotContain("change-me-");
        }
    }

    @Test
    void rejectsChangeMePlaceholderSecretsInProdWithoutEchoingValues(CapturedOutput output) {
        String placeholderSession = "change-me-local-session-secret-123";
        String placeholderMaster = "CHANGE-ME-MASTER-KEY-456";

        Throwable failure = catchThrowable(() ->
            new SpringApplicationBuilder(TagsflowBackendApplication.class)
                .web(WebApplicationType.NONE)
                .profiles("prod")
                .properties(
                    TestAutoConfigExclusions.EXCLUDE_PERSISTENCE_AUTO_CONFIG,
                    "spring.main.banner-mode=off",
                    "DB_PASSWORD=valid-prod-db-secret",
                    "SESSION_SECRET=" + placeholderSession,
                    "ENCRYPTION_MASTER_KEY=" + placeholderMaster,
                    "KEYCLOAK_CLIENT_SECRET=valid-prod-keycloak-secret"
                )
                .run()
                .close()
        );

        assertThat(failure).isInstanceOf(MissingRequiredSecretException.class);

        MissingRequiredSecretFailureAnalyzer analyzer = new MissingRequiredSecretFailureAnalyzer();
        FailureAnalysis analysis = analyzer.analyze(failure);
        assertThat(analysis).isNotNull();
        assertThat(analysis.getDescription())
            .contains("tagsflow.security.session-secret")
            .contains("tagsflow.security.encryption-master-key")
            .doesNotContain("tagsflow.security.database-password")
            .doesNotContain("tagsflow.security.keycloak-client-secret")
            .doesNotContain(placeholderSession)
            .doesNotContain(placeholderMaster);
        assertThat(analysis.getAction())
            .doesNotContain(placeholderSession)
            .doesNotContain(placeholderMaster);
        assertThat(output.getAll())
            .doesNotContain(placeholderSession)
            .doesNotContain(placeholderMaster);
    }

    @Test
    void rejectsSimultaneousProdAndCompatProfilesWithoutLeakingSecrets(CapturedOutput output) {
        String sentinelSecret = "SENTINEL_STACKED_PROFILE_SECRET_777";

        Throwable failure = catchThrowable(() ->
            new SpringApplicationBuilder(TagsflowBackendApplication.class)
                .web(WebApplicationType.NONE)
                .profiles("prod", "compat")
                .properties(
                    TestAutoConfigExclusions.EXCLUDE_PERSISTENCE_AUTO_CONFIG,
                    "spring.main.banner-mode=off",
                    "DB_PASSWORD=" + sentinelSecret,
                    "SESSION_SECRET=" + sentinelSecret,
                    "ENCRYPTION_MASTER_KEY=" + sentinelSecret,
                    "KEYCLOAK_CLIENT_SECRET=" + sentinelSecret
                )
                .run()
                .close()
        );

        assertThat(failure)
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("'prod' and 'compat'")
            .hasMessageNotContaining(sentinelSecret);
        assertThat(output.getAll()).doesNotContain(sentinelSecret);
    }

    @Test
    void failsFastBeforeDataSourceAndFlywayAutoConfigurationInitialize() {
        Throwable failure = catchThrowable(() ->
            new SpringApplicationBuilder(TagsflowBackendApplication.class)
                .web(WebApplicationType.NONE)
                .profiles("prod")
                .properties(
                    "spring.main.banner-mode=off",
                    "POSTGRES_HOST=127.0.0.1",
                    "POSTGRES_PORT=1",
                    "DB_USERNAME=tagsflow",
                    "DB_PASSWORD=valid-prod-db-secret",
                    "SESSION_SECRET=valid-prod-session-secret",
                    "KEYCLOAK_CLIENT_SECRET=valid-prod-keycloak-secret",
                    "ENCRYPTION_MASTER_KEY="
                )
                .run()
                .close()
        );

        assertThat(failure).isInstanceOf(MissingRequiredSecretException.class);
    }

    @Test
    void modelsFoundationSecurityPropertiesAsImmutableRecord() {
        assertThat(FoundationSecurityProperties.class.isRecord()).isTrue();
    }
}
