package com.tagsflow.backend;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.joran.JoranConfigurator;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.Appender;
import ch.qos.logback.core.ConsoleAppender;
import ch.qos.logback.core.OutputStreamAppender;
import com.tagsflow.backend.configuration.StructuredJsonLogEncoder;
import com.tagsflow.backend.shared.diagnostics.CorrelationContext;
import com.tagsflow.backend.shared.diagnostics.SensitiveDataRedactor;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.io.ByteArrayOutputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

class StructuredLoggingRedactionTest {

    private final ObjectMapper objectMapper = JsonMapper.builder().build();

    @Test
    void emitsValidSingleLineJsonWithUtcTimestampCorrelationOutcomeAndTraceMetadata() throws Exception {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        LoggerContext context = (LoggerContext) LoggerFactory.getILoggerFactory();
        Logger logger = context.getLogger("com.tagsflow.backend.test.structured");
        logger.setAdditive(false);
        logger.setLevel(Level.INFO);

        OutputStreamAppender<ILoggingEvent> appender = createJsonAppender(context, buffer);
        logger.addAppender(appender);
        try {
            MDC.put(CorrelationContext.CORRELATION_ID_MDC_KEY, "corr-abc-123");
            MDC.put(CorrelationContext.OUTCOME_MDC_KEY, "SUCCESS");
            MDC.put(CorrelationContext.TRACE_ID_MDC_KEY, "4bf92f3577b34da6a3ce929d0e0e4736");
            MDC.put(CorrelationContext.SPAN_ID_MDC_KEY, "00f067aa0ba902b7");

            logger.info("Foundation health check completed");
        } finally {
            MDC.clear();
            logger.detachAppender(appender);
            appender.stop();
        }

        String rawOutput = buffer.toString(StandardCharsets.UTF_8).trim();
        assertThat(rawOutput).doesNotContain("\n").doesNotContain("\r");

        JsonNode json = objectMapper.readTree(rawOutput);
        String timestamp = json.get("timestamp").asString();
        assertThat(timestamp).endsWith("Z");
        assertThat(Instant.parse(timestamp)).isNotNull();
        assertThat(json.get("level").asString()).isEqualTo("INFO");
        assertThat(json.get("logger").asString()).isEqualTo("com.tagsflow.backend.test.structured");
        assertThat(json.get("correlationId").asString()).isEqualTo("corr-abc-123");
        assertThat(json.get("outcome").asString()).isEqualTo("SUCCESS");
        assertThat(json.get("traceId").asString()).isEqualTo("4bf92f3577b34da6a3ce929d0e0e4736");
        assertThat(json.get("spanId").asString()).isEqualTo("00f067aa0ba902b7");
        assertThat(json.get("message").asString()).isEqualTo("Foundation health check completed");
    }

    @Test
    void redactsSensitiveHeadersTokensKeysCookiesCodesAndRawAiPayloadsInMessagesAndExceptions() throws Exception {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        LoggerContext context = (LoggerContext) LoggerFactory.getILoggerFactory();
        Logger logger = context.getLogger("com.tagsflow.backend.test.redaction");
        logger.setAdditive(false);
        logger.setLevel(Level.INFO);

        OutputStreamAppender<ILoggingEvent> appender = createJsonAppender(context, buffer);
        logger.addAppender(appender);

        List<String> forbiddenRawSecrets = List.of(
            "eyJhbGciOiJIUzI1NiJ9.secretPayload.sig123",
            "dXNlcjpzZWNyZXRwYXNz",
            "abc123sessionValue",
            "xyz987cookieValue",
            "gsk_testSecretKey123456",
            "superSecret99",
            "myDbPass!",
            "topSecretVal88",
            "tokValue77",
            "apiKeyVal66",
            "authCode99",
            "secret user text about project",
            "private model answer text",
            "confidential prompt input",
            "gsk_exceptionKey999",
            "exceptionDbPass!"
        );

        try {
            MDC.put(CorrelationContext.CORRELATION_ID_MDC_KEY, "corr-redaction-01");
            MDC.put(CorrelationContext.OUTCOME_MDC_KEY, "FAILURE");

            logger.info("Inbound header Authorization: Bearer eyJhbGciOiJIUzI1NiJ9.secretPayload.sig123");
            logger.info("Inbound header Authorization: Basic dXNlcjpzZWNyZXRwYXNz");
            logger.info("Inbound Cookie: SESSION=abc123sessionValue");
            logger.info("Outbound Set-Cookie: SESSION=xyz987cookieValue; HttpOnly; Secure");
            logger.info("Provider key gsk_testSecretKey123456 rejected");
            logger.info("OAuth payload client_secret=superSecret99 password=myDbPass! secret=topSecretVal88 token=tokValue77 api_key=apiKeyVal66 code=authCode99");
            logger.info("AI debug rawPrompt=secret user text about project, rawResponse=private model answer text");
            logger.info("AI request prompt=confidential prompt input");
            logger.error(
                "Upstream call failed",
                new IllegalStateException("Rejected gsk_exceptionKey999 with password=exceptionDbPass!")
            );
        } finally {
            MDC.clear();
            logger.detachAppender(appender);
            appender.stop();
        }

        String rawOutput = buffer.toString(StandardCharsets.UTF_8).trim();
        String[] lines = rawOutput.split("\\R");
        assertThat(lines).hasSize(9);

        for (String line : lines) {
            JsonNode parsed = objectMapper.readTree(line);
            assertThat(parsed.get("correlationId").asString()).isEqualTo("corr-redaction-01");
            assertThat(parsed.get("outcome").asString()).isEqualTo("FAILURE");
        }

        for (String forbidden : forbiddenRawSecrets) {
            assertThat(rawOutput)
                .as("Formatted JSON log output must never contain raw secret: %s", forbidden)
                .doesNotContain(forbidden);
        }

        assertThat(rawOutput).contains(SensitiveDataRedactor.REDACTED_PLACEHOLDER);

        JsonNode exceptionEvent = objectMapper.readTree(lines[8]);
        assertThat(exceptionEvent.get("exception").get("type").asString())
            .isEqualTo(IllegalStateException.class.getName());
        assertThat(exceptionEvent.get("exception").get("message").asString())
            .contains(SensitiveDataRedactor.REDACTED_PLACEHOLDER)
            .doesNotContain("gsk_exceptionKey999")
            .doesNotContain("exceptionDbPass!");
    }

    @Test
    void redactsEntireMultilineAiPayloadsInMessagesAndExceptions() throws Exception {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        LoggerContext context = (LoggerContext) LoggerFactory.getILoggerFactory();
        Logger logger = context.getLogger("com.tagsflow.backend.test.multiline-redaction");
        logger.setAdditive(false);
        logger.setLevel(Level.INFO);

        OutputStreamAppender<ILoggingEvent> appender = createJsonAppender(context, buffer);
        logger.addAppender(appender);
        try {
            MDC.put(CorrelationContext.CORRELATION_ID_MDC_KEY, "corr-multiline-01");
            MDC.put(CorrelationContext.OUTCOME_MDC_KEY, "FAILURE");

            logger.error(
                "AI request rawPrompt=Sketch a lighthouse\n\nUse violet lanterns",
                new IllegalStateException("AI response rawResponse=A silver lighthouse\r\nWith a glass staircase")
            );
        } finally {
            MDC.clear();
            logger.detachAppender(appender);
            appender.stop();
        }

        String rawOutput = buffer.toString(StandardCharsets.UTF_8);
        assertThat(rawOutput)
            .doesNotContain("Sketch a lighthouse", "Use violet lanterns", "A silver lighthouse", "With a glass staircase")
            .endsWith("\n");
        String event = rawOutput.substring(0, rawOutput.length() - 1);
        assertThat(event).doesNotContain("\n", "\r");

        JsonNode parsed = objectMapper.readTree(event);
        assertThat(parsed.get("correlationId").asString()).isEqualTo("corr-multiline-01");
        assertThat(parsed.get("outcome").asString()).isEqualTo("FAILURE");
        assertThat(parsed.get("message").asString())
            .isEqualTo("AI request rawPrompt=" + SensitiveDataRedactor.REDACTED_PLACEHOLDER);
        assertThat(parsed.get("exception").get("type").asString()).isEqualTo(IllegalStateException.class.getName());
        assertThat(parsed.get("exception").get("message").asString())
            .isEqualTo("AI response rawResponse=" + SensitiveDataRedactor.REDACTED_PLACEHOLDER);
    }

    @Test
    void redactsLongUnquotedAiPayloadsThroughTheEndOfTheEventAndRemainsIdempotent() {
        String logMessage = "AI request prompt=" + "a fictional line\r\n".repeat(5_000) + "the last line";

        assertTimeoutPreemptively(Duration.ofSeconds(1), () -> {
            String redacted = SensitiveDataRedactor.redact(logMessage);
            assertThat(redacted).isEqualTo("AI request prompt=" + SensitiveDataRedactor.REDACTED_PLACEHOLDER);
            assertThat(SensitiveDataRedactor.redact(redacted)).isEqualTo(redacted);
        });
    }

    @Test
    void redactsFreeTextAiPayloadsThatStartWithQuotedOrBracketedText() {
        for (String value : List.of(
            "\"Scene one\"\nA violet lighthouse",
            "'Scene two'\r\nA glass staircase",
            "[\"Scene three\"]\nA silver lantern",
            "{\"scene\":4}\r\nA map of the harbor"
        )) {
            assertThat(SensitiveDataRedactor.redact("AI response rawResponse=" + value))
                .isEqualTo("AI response rawResponse=" + SensitiveDataRedactor.REDACTED_PLACEHOLDER);
        }

        String jsonWithContinuation = "{\"rawPrompt\":\"Scene five\",\"status\":200}\nA paper boat";
        assertThat(SensitiveDataRedactor.redact(jsonWithContinuation))
            .isEqualTo("{\"rawPrompt\":\"" + SensitiveDataRedactor.REDACTED_PLACEHOLDER + "\"");
    }

    @Test
    void keepsValidJsonAndSiblingMetadataWhenRedactingNativeAiScalars() {
        String event = "{\"rawPrompt\":true, \"rawResponse\":-12.5e2, \"systemPrompt\":null, \"status\":200}";

        String redacted = SensitiveDataRedactor.redact(event);
        assertThat(redacted)
            .doesNotContain("true", "-12.5e2", "null")
            .contains("\"status\":200");
        JsonNode parsed = objectMapper.readTree(redacted);
        for (String key : List.of("rawPrompt", "rawResponse", "systemPrompt")) {
            assertThat(parsed.get(key).asString()).isEqualTo(SensitiveDataRedactor.REDACTED_PLACEHOLDER);
        }
        assertThat(parsed.get("status").asInt()).isEqualTo(200);
        assertThat(SensitiveDataRedactor.redact(redacted)).isEqualTo(redacted);
    }

    @Test
    void redactsAnAiLabelInsideAJsonMessageAndKeepsOnlyVerifiedSiblings() {
        String event = "{\"message\":\"AI response rawResponse=Scene six\\nLanterns on the pier\",\"status\":200}";

        String redacted = SensitiveDataRedactor.redact(event);
        JsonNode parsed = objectMapper.readTree(redacted);
        assertThat(parsed.get("message").asString()).isEqualTo(SensitiveDataRedactor.REDACTED_PLACEHOLDER);
        assertThat(parsed.get("status").asInt()).isEqualTo(200);
        assertThat(SensitiveDataRedactor.redact(redacted)).isEqualTo(redacted);

        String withContinuation = event + "\r\nA paper boat";
        assertThat(SensitiveDataRedactor.redact(withContinuation))
            .isEqualTo("{\"message\":\"" + SensitiveDataRedactor.REDACTED_PLACEHOLDER + "\"");
    }

    @Test
    void logbackSpringXmlWiresStructuredJsonLogEncoderOnConsoleAppender() throws Exception {
        URL logbackConfig = getClass().getClassLoader().getResource("logback-spring.xml");
        assertThat(logbackConfig)
            .as("src/main/resources/logback-spring.xml must exist on the classpath")
            .isNotNull();

        LoggerContext isolatedContext = new LoggerContext();
        try {
            JoranConfigurator configurator = new JoranConfigurator();
            configurator.setContext(isolatedContext);
            configurator.doConfigure(logbackConfig);

            Logger root = isolatedContext.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME);
            Iterator<Appender<ILoggingEvent>> appenders = root.iteratorForAppenders();
            assertThat(appenders.hasNext()).isTrue();

            Appender<ILoggingEvent> appender = appenders.next();
            assertThat(appender).isInstanceOf(ConsoleAppender.class);
            ConsoleAppender<ILoggingEvent> consoleAppender = (ConsoleAppender<ILoggingEvent>) appender;
            assertThat(consoleAppender.getEncoder()).isInstanceOf(StructuredJsonLogEncoder.class);
        } finally {
            isolatedContext.stop();
        }
    }

    @Test
    void handlesLargeQuotedPayloadsAndBackslashStormsWithoutStackOverflowOrReDoS() {
        String largeSecret = "s".repeat(20_000);
        String largeRawPromptJson = "{\"rawPrompt\":\"" + largeSecret + "\",\"status\":\"ok\"}";
        String largeTokenQuoted = "token=\"" + largeSecret + "\"";
        String unclosedEvenBackslashes = "token=\"" + "\\".repeat(84);
        String unclosedOddBackslashes = "token=\"" + "\\".repeat(85);
        String escapedQuoteFlood = "token=\"" + "\\\"".repeat(5_000) + "\"";

        assertTimeoutPreemptively(Duration.ofSeconds(1), () -> {
            String redactedPrompt = SensitiveDataRedactor.redact(largeRawPromptJson);
            assertThat(redactedPrompt)
                .contains(SensitiveDataRedactor.REDACTED_PLACEHOLDER)
                .contains("\"status\":\"ok\"")
                .doesNotContain("ssssssss");

            String redactedToken = SensitiveDataRedactor.redact(largeTokenQuoted);
            assertThat(redactedToken)
                .contains(SensitiveDataRedactor.REDACTED_PLACEHOLDER)
                .doesNotContain("ssssssss");

            String redactedEven = SensitiveDataRedactor.redact(unclosedEvenBackslashes);
            assertThat(redactedEven)
                .contains(SensitiveDataRedactor.REDACTED_PLACEHOLDER)
                .doesNotContain("\\\\\\\\");

            String redactedOdd = SensitiveDataRedactor.redact(unclosedOddBackslashes);
            assertThat(redactedOdd)
                .contains(SensitiveDataRedactor.REDACTED_PLACEHOLDER)
                .doesNotContain("\\\\\\\\");

            String redactedEscapedFlood = SensitiveDataRedactor.redact(escapedQuoteFlood);
            assertThat(redactedEscapedFlood)
                .contains(SensitiveDataRedactor.REDACTED_PLACEHOLDER)
                .doesNotContain("\\\"\\\"");
        });
    }

    @Test
    void redactsMultilineTruncatedJsonHeadersHyphenatedKeysUnquotedCommasGroqPrefixJwtsAndPemKeys() {
        String standaloneJwt = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9"
            + ".eyJzdWIiOiJ1c2VyLXNlY3JldC0xMjMifQ"
            + ".SflKxwRJSMeKKF2QT4fwpMeJf36POk6yJV_adQssw5c";
        String pemHeader = String.join(" ", "-----BEGIN", "PRIVATE KEY-----");
        String pemFooter = String.join(" ", "-----END", "PRIVATE KEY-----");
        String pemBlock = pemHeader + "\nMIIEvFixturePrivateKeyBody12345\n" + pemFooter;
        String truncatedPem = String.join(" ", "-----BEGIN", "RSA PRIVATE KEY-----")
            + "\nMIIEpTruncatedKeyBody67890";

        String multilineJson = "{\"rawPrompt\": \"Line 1 secret\nLine 2 secret\", \"ok\": true}";
        assertThat(SensitiveDataRedactor.redact(multilineJson))
            .contains(SensitiveDataRedactor.REDACTED_PLACEHOLDER)
            .contains("\"ok\": true")
            .doesNotContain("Line 1 secret")
            .doesNotContain("Line 2 secret");

        String truncatedJson = "{\"rawResponse\": \"partial secret payload";
        assertThat(SensitiveDataRedactor.redact(truncatedJson))
            .contains(SensitiveDataRedactor.REDACTED_PLACEHOLDER)
            .doesNotContain("partial secret payload");

        String jsonCookie = "{\"Cookie\": \"SESSION=jsonCookieSecret99\", \"status\": 200}";
        assertThat(SensitiveDataRedactor.redact(jsonCookie))
            .contains(SensitiveDataRedactor.REDACTED_PLACEHOLDER)
            .contains("\"status\": 200")
            .doesNotContain("jsonCookieSecret99");

        String jsonAuth = "{\"Authorization\": \"ApiKey secret123\", \"status\": 401}";
        assertThat(SensitiveDataRedactor.redact(jsonAuth))
            .contains(SensitiveDataRedactor.REDACTED_PLACEHOLDER)
            .contains("\"status\": 401")
            .doesNotContain("secret123");

        String setCookieWithCommaDate =
            "Set-Cookie: Expires=Thu, 01 Jan 2026 00:00:00 GMT; SESSION=secretCookie99";
        assertThat(SensitiveDataRedactor.redact(setCookieWithCommaDate))
            .contains(SensitiveDataRedactor.REDACTED_PLACEHOLDER)
            .doesNotContain("secretCookie99");

        String hyphenatedMasterKey = "tagsflow.security.encryption-master-key=secretMaster99";
        assertThat(SensitiveDataRedactor.redact(hyphenatedMasterKey))
            .contains(SensitiveDataRedactor.REDACTED_PLACEHOLDER)
            .doesNotContain("secretMaster99");

        String xApiKeyHeader = "X-Api-Key: secretApi99";
        assertThat(SensitiveDataRedactor.redact(xApiKeyHeader))
            .contains(SensitiveDataRedactor.REDACTED_PLACEHOLDER)
            .doesNotContain("secretApi99");

        String unquotedPromptWithComma = "rawPrompt=first part, second secret part";
        assertThat(SensitiveDataRedactor.redact(unquotedPromptWithComma))
            .contains(SensitiveDataRedactor.REDACTED_PLACEHOLDER)
            .doesNotContain("first part")
            .doesNotContain("second secret part");

        String prefixedGroqKey = "provider failed for key_gsk_secretToken99";
        assertThat(SensitiveDataRedactor.redact(prefixedGroqKey))
            .contains(SensitiveDataRedactor.REDACTED_PLACEHOLDER)
            .doesNotContain("gsk_secretToken99")
            .doesNotContain("secretToken99");

        assertThat(SensitiveDataRedactor.redact("received token " + standaloneJwt))
            .contains(SensitiveDataRedactor.REDACTED_PLACEHOLDER)
            .doesNotContain("eyJzdWIiOiJ1c2VyLXNlY3JldC0xMjMifQ");

        assertThat(SensitiveDataRedactor.redact("loaded " + pemBlock))
            .contains(SensitiveDataRedactor.REDACTED_PLACEHOLDER)
            .doesNotContain("MIIEvFixturePrivateKeyBody12345");

        assertThat(SensitiveDataRedactor.redact("truncated " + truncatedPem))
            .contains(SensitiveDataRedactor.REDACTED_PLACEHOLDER)
            .doesNotContain("MIIEpTruncatedKeyBody67890");
    }

    @Test
    void redactsPrefixedAndCamelCaseSecretKeysWhilePreservingBenignCodes() {
        List<String> secretSamples = List.of(
            "tagsflow.security.keycloak-client-secret=kcSecret99",
            "KEYCLOAK_CLIENT_SECRET=kcEnvSecret99",
            "POSTGRES_PASSWORD=pgSecret99",
            "KC_BOOTSTRAP_ADMIN_PASSWORD=kcAdminSecret99",
            "GROQ_API_KEY=opaqueGroqKey99",
            "X-CSRF-TOKEN: csrfTokenSecret99"
        );
        List<String> secretValues = List.of(
            "kcSecret99",
            "kcEnvSecret99",
            "pgSecret99",
            "kcAdminSecret99",
            "opaqueGroqKey99",
            "csrfTokenSecret99"
        );

        for (int i = 0; i < secretSamples.size(); i++) {
            String redacted = SensitiveDataRedactor.redact(secretSamples.get(i));
            assertThat(redacted)
                .as("Prefixed secret sample must be redacted: %s", secretSamples.get(i))
                .contains(SensitiveDataRedactor.REDACTED_PLACEHOLDER)
                .doesNotContain(secretValues.get(i));
        }

        String camelCaseJson = "{\"keycloakClientSecret\":\"camelSecret99\",\"status\":200}";
        assertThat(SensitiveDataRedactor.redact(camelCaseJson))
            .contains(SensitiveDataRedactor.REDACTED_PLACEHOLDER)
            .contains("\"status\":200")
            .doesNotContain("camelSecret99");

        String benignControl = "status_code=200 error-code=404";
        assertThat(SensitiveDataRedactor.redact(benignControl))
            .isEqualTo(benignControl);
    }

    @Test
    void redactsJsonArrayHeadersJsonObjectAiPayloadsAndUnquotedNumericJsonSecrets() {
        String combinedArrayHeaders =
            "{\"Cookie\":[\"SESSION=arrayCookieSecret99\"],"
                + "\"Set-Cookie\":[\"SESSION=arraySetCookie99; HttpOnly\"],"
                + "\"Authorization\":[\"ApiKey arrayApiKey99\"]}";
        assertThat(SensitiveDataRedactor.redact(combinedArrayHeaders))
            .contains(SensitiveDataRedactor.REDACTED_PLACEHOLDER)
            .doesNotContain("arrayCookieSecret99")
            .doesNotContain("arraySetCookie99")
            .doesNotContain("arrayApiKey99");

        assertThat(SensitiveDataRedactor.redact("{\"Set-Cookie\":[\"SESSION=singleSetCookie99; HttpOnly\"]}"))
            .contains(SensitiveDataRedactor.REDACTED_PLACEHOLDER)
            .doesNotContain("singleSetCookie99");

        assertThat(SensitiveDataRedactor.redact("{\"Authorization\":[\"ApiKey singleApiKey99\"]}"))
            .contains(SensitiveDataRedactor.REDACTED_PLACEHOLDER)
            .doesNotContain("singleApiKey99");

        String combinedAiPayloads =
            "{\"rawPrompt\":{\"messages\":[{\"content\":\"confidential prompt secret\"}]},"
                + "\"rawResponse\":{\"choices\":[{\"text\":\"private reply secret\"}]}}";
        assertThat(SensitiveDataRedactor.redact(combinedAiPayloads))
            .contains(SensitiveDataRedactor.REDACTED_PLACEHOLDER)
            .doesNotContain("confidential prompt secret")
            .doesNotContain("private reply secret");

        assertThat(SensitiveDataRedactor.redact(
            "{\"rawResponse\":{\"choices\":[{\"text\":\"standalone reply secret\"}]}}"
        ))
            .contains(SensitiveDataRedactor.REDACTED_PLACEHOLDER)
            .doesNotContain("standalone reply secret");

        String unquotedNumericJsonSecret = "{\"code\":987654,\"status\":200}";
        assertThat(SensitiveDataRedactor.redact(unquotedNumericJsonSecret))
            .contains(SensitiveDataRedactor.REDACTED_PLACEHOLDER)
            .contains("\"status\":200")
            .doesNotContain("987654");

        String stringValuedJsonHeader = "{\"Cookie\":\"SESSION=strCookie99\",\"status\":200}";
        assertThat(SensitiveDataRedactor.redact(stringValuedJsonHeader))
            .contains(SensitiveDataRedactor.REDACTED_PLACEHOLDER)
            .contains("\"status\":200")
            .doesNotContain("strCookie99");
    }

    @Test
    void redactsSingleLineJsonContainersPreservingSiblingFieldsAndValidJson() throws Exception {
        List<String[]> cases = List.of(
            new String[] {
                "{\"X-Api-Key\":[\"opaqueKey99\"],\"status\":200}",
                "{\"X-Api-Key\":\"[REDACTED]\",\"status\":200}",
                "opaqueKey99",
                "X-Api-Key"
            },
            new String[] {
                "{\"X-CSRF-TOKEN\":[\"csrfSecret99\"],\"status\":200}",
                "{\"X-CSRF-TOKEN\":\"[REDACTED]\",\"status\":200}",
                "csrfSecret99",
                "X-CSRF-TOKEN"
            },
            new String[] {
                "{\"client_secret\":{\"value\":\"kcSecret99\"},\"status\":200}",
                "{\"client_secret\":\"[REDACTED]\",\"status\":200}",
                "kcSecret99",
                "client_secret"
            },
            new String[] {
                "{\"Cookie\":[\"SESSION=abc\"],\"status\":200}",
                "{\"Cookie\":\"[REDACTED]\",\"status\":200}",
                "SESSION=abc",
                "Cookie"
            }
        );

        for (String[] testCase : cases) {
            String redacted = SensitiveDataRedactor.redact(testCase[0]);
            assertThat(redacted)
                .isEqualTo(testCase[1])
                .doesNotContain(testCase[2]);

            JsonNode parsed = objectMapper.readTree(redacted);
            assertThat(parsed.get(testCase[3]).asString()).isEqualTo(SensitiveDataRedactor.REDACTED_PLACEHOLDER);
            assertThat(parsed.get("status").asInt()).isEqualTo(200);
        }
    }

    @Test
    void redactsPrettyPrintedMultilineAndNestedContainersWithEscapes() throws Exception {
        String prettyPrompt =
            "{\"rawPrompt\": {\n"
                + "  \"messages\": [{\"content\": \"secret with } and \\\"quote\\\" and \\\\\\\\\"}]\n"
                + "}, \"status\": 200}";
        String redactedPrompt = SensitiveDataRedactor.redact(prettyPrompt);
        assertThat(redactedPrompt)
            .isEqualTo("{\"rawPrompt\": \"[REDACTED]\", \"status\": 200}")
            .doesNotContain("secret with");
        JsonNode parsedPrompt = objectMapper.readTree(redactedPrompt);
        assertThat(parsedPrompt.get("rawPrompt").asString()).isEqualTo(SensitiveDataRedactor.REDACTED_PLACEHOLDER);
        assertThat(parsedPrompt.get("status").asInt()).isEqualTo(200);

        String prettyCookie = "{\"Cookie\": [\n  \"SESSION=abc\"\n]}";
        String redactedCookie = SensitiveDataRedactor.redact(prettyCookie);
        assertThat(redactedCookie)
            .isEqualTo("{\"Cookie\": \"[REDACTED]\"}")
            .doesNotContain("SESSION=abc");
        JsonNode parsedCookie = objectMapper.readTree(redactedCookie);
        assertThat(parsedCookie.get("Cookie").asString()).isEqualTo(SensitiveDataRedactor.REDACTED_PLACEHOLDER);
    }

    @Test
    void failsClosedOnTruncatedContainersAndHandlesDeeplyNestedContainersWithoutStackOverflow() {
        String truncatedContainer = "{\"rawPrompt\": {\"messages\": [{\"content\": \"truncatedSecret";
        String redactedTruncated = SensitiveDataRedactor.redact(truncatedContainer);
        assertThat(redactedTruncated)
            .isEqualTo("{\"rawPrompt\": \"[REDACTED]\"")
            .doesNotContain("truncatedSecret");

        String deeplyNested = "{\"rawPrompt\":" + "[{\"item\":".repeat(2_500)
            + "\"deepSecret99\"" + "}]".repeat(2_500) + ",\"status\":200}";
        assertTimeoutPreemptively(Duration.ofSeconds(1), () -> {
            String redactedNested = SensitiveDataRedactor.redact(deeplyNested);
            assertThat(redactedNested)
                .isEqualTo("{\"rawPrompt\":\"[REDACTED]\",\"status\":200}")
                .doesNotContain("deepSecret99");
        });
    }

    @Test
    void redactsAcronymPrefixedCamelCaseSecretKeysWhilePreservingBenignControls() throws Exception {
        List<String[]> secretCases = List.of(
            new String[] {"CSRFToken=csrfAcronymSecret99", "csrfAcronymSecret99"},
            new String[] {"DBPassword=dbAcronymSecret99", "dbAcronymSecret99"},
            new String[] {"OIDCClientSecret=oidcAcronymSecret99", "oidcAcronymSecret99"},
            new String[] {"JWTToken=jwtAcronymSecret99", "jwtAcronymSecret99"},
            new String[] {"AESMasterKey=aesAcronymSecret99", "aesAcronymSecret99"}
        );
        for (String[] secretCase : secretCases) {
            assertThat(SensitiveDataRedactor.redact(secretCase[0]))
                .as("Acronym-prefixed key must be redacted: %s", secretCase[0])
                .contains(SensitiveDataRedactor.REDACTED_PLACEHOLDER)
                .doesNotContain(secretCase[1]);
        }

        String oidcJsonContainer = "{\"OIDCClientSecret\":{\"value\":\"kcSecret99\"},\"status\":200}";
        String redactedContainer = SensitiveDataRedactor.redact(oidcJsonContainer);
        assertThat(redactedContainer)
            .isEqualTo("{\"OIDCClientSecret\":\"[REDACTED]\",\"status\":200}")
            .doesNotContain("kcSecret99");
        JsonNode parsed = objectMapper.readTree(redactedContainer);
        assertThat(parsed.get("OIDCClientSecret").asString()).isEqualTo(SensitiveDataRedactor.REDACTED_PLACEHOLDER);
        assertThat(parsed.get("status").asInt()).isEqualTo(200);

        String benignControls = "statusCode=200 errorCode=E_AUTH tokenCount=42";
        assertThat(SensitiveDataRedactor.redact(benignControls)).isEqualTo(benignControls);
    }

    @Test
    void redactsPrefixedAiPayloadKeysWhilePreservingBarePromptBoundaryControls() {
        List<String[]> aiPayloadCases = List.of(
            new String[] {"system_prompt=systemPromptSecret99", "systemPromptSecret99"},
            new String[] {"user_prompt=userPromptSecret99", "userPromptSecret99"},
            new String[] {"groq_raw_prompt=groqRawPromptSecret99", "groqRawPromptSecret99"},
            new String[] {"systemPrompt=camelSystemSecret99", "camelSystemSecret99"},
            new String[] {"userPrompt=camelUserSecret99", "camelUserSecret99"},
            new String[] {"aiRawPrompt=aiRawPromptSecret99", "aiRawPromptSecret99"},
            new String[] {"LLMRawResponse=llmRawResponseSecret99", "llmRawResponseSecret99"}
        );
        for (String[] aiCase : aiPayloadCases) {
            assertThat(SensitiveDataRedactor.redact(aiCase[0]))
                .as("Prefixed AI payload key must be redacted: %s", aiCase[0])
                .contains(SensitiveDataRedactor.REDACTED_PLACEHOLDER)
                .doesNotContain(aiCase[1]);
        }

        String benignPromptControls = "show_prompt=true confirm-prompt=false promptVersion=2";
        assertThat(SensitiveDataRedactor.redact(benignPromptControls)).isEqualTo(benignPromptControls);
    }

    @Test
    void maintainsIdempotencyAndBlocksRedactedPrefixBypass() {
        assertThat(SensitiveDataRedactor.redact("api_key=gsk_test1234"))
            .isEqualTo("api_key=[REDACTED]");
        assertThat(SensitiveDataRedactor.redact("[api_key=gsk_test1234]"))
            .isEqualTo("[api_key=[REDACTED]]");
        assertThat(SensitiveDataRedactor.redact("api_key=[REDACTED]realSecret"))
            .isEqualTo("api_key=[REDACTED]");

        List<String> idempotencySamples = List.of(
            "api_key=gsk_test1234",
            "[api_key=gsk_test1234]",
            "api_key=[REDACTED]realSecret",
            "Authorization: Bearer eyJhbGciOiJIUzI1NiJ9.secretPayload.sig123",
            "Set-Cookie: SESSION=abc123; HttpOnly",
            "rawPrompt=confidential prompt input",
            "{\"Cookie\":[\"SESSION=abc\"],\"status\":200}",
            "{\"X-Api-Key\":[\"opaqueKey99\"],\"status\":200}",
            "{\"client_secret\":{\"value\":\"kcSecret99\"},\"status\":200}"
        );

        for (String sample : idempotencySamples) {
            String once = SensitiveDataRedactor.redact(sample);
            String twice = SensitiveDataRedactor.redact(once);
            assertThat(twice)
                .as("Redaction must be idempotent for sample: %s", sample)
                .isEqualTo(once);
        }
    }

    @Test
    void structuredJsonLogEncoderFallsBackSafelyOnStackOverflowError() {
        StructuredJsonLogEncoder encoder = new StructuredJsonLogEncoder();
        ILoggingEvent throwingEvent = org.mockito.Mockito.mock(ILoggingEvent.class);
        org.mockito.Mockito.when(throwingEvent.getFormattedMessage()).thenThrow(new StackOverflowError("simulated"));

        String encoded = new String(encoder.encode(throwingEvent), StandardCharsets.UTF_8);
        assertThat(encoded).isEqualTo("{\"level\":\"ERROR\",\"message\":\"[LOG_ENCODING_ERROR]\"}\n");
    }

    @Test
    void correlationContextValidatesSafeValuesAndReplacesInjectedOrOversizedInputs() {
        assertThat(CorrelationContext.resolveCorrelationId("req-123_abc.01")).isEqualTo("req-123_abc.01");

        for (String unsafe : List.of(
            "",
            "   ",
            "line1\nline2",
            "line1\r\nInjected: header",
            "has spaces",
            "x".repeat(65)
        )) {
            String resolved = CorrelationContext.resolveCorrelationId(unsafe);
            assertThat(resolved).isNotEqualTo(unsafe);
            assertThat(UUID.fromString(resolved)).isNotNull();
        }
    }

    private static OutputStreamAppender<ILoggingEvent> createJsonAppender(
        LoggerContext context,
        ByteArrayOutputStream buffer
    ) {
        StructuredJsonLogEncoder encoder = new StructuredJsonLogEncoder();
        encoder.setContext(context);
        encoder.start();

        OutputStreamAppender<ILoggingEvent> appender = new OutputStreamAppender<>();
        appender.setContext(context);
        appender.setEncoder(encoder);
        appender.setOutputStream(buffer);
        appender.start();
        return appender;
    }
}
