package com.tagsflow.backend;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.tagsflow.backend.configuration.error.GlobalProblemDetailsExceptionHandler;
import com.tagsflow.backend.configuration.error.ProblemDetailFactory;
import com.tagsflow.backend.shared.diagnostics.CorrelationContext;
import com.tagsflow.backend.shared.diagnostics.SensitiveDataRedactor;
import com.tagsflow.backend.shared.error.ApiErrorCode;
import com.tagsflow.backend.shared.error.FieldViolation;
import com.tagsflow.backend.shared.error.TagsflowException;
import org.slf4j.LoggerFactory;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = TestAutoConfigExclusions.EXCLUDE_PERSISTENCE_AUTO_CONFIG)
@AutoConfigureMockMvc
@Import(ProblemDetailsErrorContractTest.ProblemFixtureController.class)
class ProblemDetailsErrorContractTest {

    private static final String FIXTURE_BASE = "/test/problems";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProblemDetailFactory problemDetailFactory;

    // S3-01: 400 VALIDATION_ERROR across Bean Validation, HandlerMethodValidation, ConstraintViolation,
    // MethodArgumentTypeMismatch, MissingServletRequestParameter, MissingRequestHeader
    @Test
    void returnsProblemDetailForBeanValidationErrors() throws Exception {
        MvcResult result = mockMvc.perform(post(FIXTURE_BASE + "/validate-body")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"\",\"apiKey\":\"ok\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andReturn();

        JsonNode body = assertProblemEnvelope(result, ApiErrorCode.VALIDATION_ERROR, FIXTURE_BASE + "/validate-body");
        assertThat(body.has("fieldErrors")).isTrue();
        assertThat(body.get("fieldErrors").isArray()).isTrue();
        assertThat(body.get("fieldErrors").size()).isGreaterThanOrEqualTo(1);
        assertThat(body.get("fieldErrors").get(0).get("field").asString()).isEqualTo("name");
        assertThat(body.get("fieldErrors").get(0).get("message").asString()).isNotBlank();
    }

    @Test
    void returnsProblemDetailForHandlerMethodValidationException() throws Exception {
        MvcResult result = mockMvc.perform(get(FIXTURE_BASE + "/validate-param")
                .param("limit", "0"))
            .andExpect(status().isBadRequest())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andReturn();

        JsonNode body = assertProblemEnvelope(result, ApiErrorCode.VALIDATION_ERROR, FIXTURE_BASE + "/validate-param");
        assertThat(body.has("fieldErrors")).isTrue();
        assertThat(body.get("fieldErrors").size()).isGreaterThanOrEqualTo(1);
    }

    @Test
    void preservesNestedFieldPathInHandlerMethodValidationErrors() throws Exception {
        MvcResult result = mockMvc.perform(post(FIXTURE_BASE + "/validate-batch")
                .contentType(MediaType.APPLICATION_JSON)
                .content("[{\"name\":\"\",\"apiKey\":\"ok\"}]"))
            .andExpect(status().isBadRequest())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andReturn();

        JsonNode body = assertProblemEnvelope(result, ApiErrorCode.VALIDATION_ERROR, FIXTURE_BASE + "/validate-batch");
        assertThat(body.has("fieldErrors")).isTrue();
        assertThat(body.get("fieldErrors").size()).isGreaterThanOrEqualTo(1);
        assertThat(body.get("fieldErrors").get(0).get("field").asString()).isEqualTo("name");
        assertThat(body.get("fieldErrors").get(0).get("field").asString()).isNotEqualTo("items");
    }

    @Test
    void returnsProblemDetailForConstraintViolationException() throws Exception {
        MvcResult result = mockMvc.perform(get(FIXTURE_BASE + "/constraint-violation"))
            .andExpect(status().isBadRequest())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andReturn();

        JsonNode body = assertProblemEnvelope(result, ApiErrorCode.VALIDATION_ERROR, FIXTURE_BASE + "/constraint-violation");
        assertThat(body.has("fieldErrors")).isTrue();
        assertThat(body.get("fieldErrors").size()).isGreaterThanOrEqualTo(1);
        assertThat(result.getResponse().getContentAsString()).doesNotContain("gsk_live_CONSTRAINT_SECRET_9999");
    }

    @Test
    void returnsProblemDetailForTypeMismatchMissingParamAndMissingHeader() throws Exception {
        MvcResult mismatch = mockMvc.perform(get(FIXTURE_BASE + "/items/not-a-uuid"))
            .andExpect(status().isBadRequest())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andReturn();
        JsonNode mismatchBody = assertProblemEnvelope(mismatch, ApiErrorCode.VALIDATION_ERROR, FIXTURE_BASE + "/items/not-a-uuid");
        assertThat(mismatchBody.get("fieldErrors").get(0).get("field").asString()).isEqualTo("id");
        assertThat(mismatchBody.get("fieldErrors").get(0).get("message").asString()).doesNotContain("not-a-uuid");

        MvcResult missingParam = mockMvc.perform(get(FIXTURE_BASE + "/missing-param"))
            .andExpect(status().isBadRequest())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andReturn();
        JsonNode missingParamBody = assertProblemEnvelope(missingParam, ApiErrorCode.VALIDATION_ERROR, FIXTURE_BASE + "/missing-param");
        assertThat(missingParamBody.get("fieldErrors").get(0).get("field").asString()).isEqualTo("workspaceId");

        MvcResult missingHeader = mockMvc.perform(get(FIXTURE_BASE + "/missing-header"))
            .andExpect(status().isBadRequest())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andReturn();
        JsonNode missingHeaderBody = assertProblemEnvelope(missingHeader, ApiErrorCode.VALIDATION_ERROR, FIXTURE_BASE + "/missing-header");
        assertThat(missingHeaderBody.get("fieldErrors").get(0).get("field").asString()).isEqualTo("Idempotency-Key");
    }

    // S3-02: Zero-leak in fieldErrors — rejected secret values must never be echoed
    @Test
    void neverEchoesRejectedSecretValuesInFieldErrors() throws Exception {
        String secretValue = "gsk_live_SUPER_SECRET_1234567890";
        MvcResult result = mockMvc.perform(post(FIXTURE_BASE + "/validate-body")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Valid Name\",\"apiKey\":\"" + secretValue + "\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andReturn();

        String rawBody = result.getResponse().getContentAsString();
        JsonNode body = assertProblemEnvelope(result, ApiErrorCode.VALIDATION_ERROR, FIXTURE_BASE + "/validate-body");
        assertThat(body.has("fieldErrors")).isTrue();
        assertThat(body.get("fieldErrors").get(0).get("field").asString()).isEqualTo("apiKey");
        assertThat(rawBody)
            .doesNotContain(secretValue)
            .doesNotContain("gsk_live")
            .doesNotContain("rejectedValue");
    }

    // S3-03: 400 MALFORMED_REQUEST for broken JSON with fixed generic detail and no fieldErrors
    @Test
    void returnsGenericSafeMalformedRequestForBrokenJson() throws Exception {
        MvcResult result = mockMvc.perform(post(FIXTURE_BASE + "/validate-body")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\": \"broken"))
            .andExpect(status().isBadRequest())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andReturn();

        String rawBody = result.getResponse().getContentAsString();
        JsonNode body = assertProblemEnvelope(result, ApiErrorCode.MALFORMED_REQUEST, FIXTURE_BASE + "/validate-body");
        assertThat(body.has("fieldErrors")).isFalse();
        assertThat(rawBody)
            .doesNotContain("tools.jackson")
            .doesNotContain("JsonParse")
            .doesNotContain("StreamRead")
            .doesNotContain("Unexpected end-of-input");
    }

    // S3-04: 401 UNAUTHENTICATED, 403 FORBIDDEN, 405 METHOD_NOT_ALLOWED, 415 UNSUPPORTED_MEDIA_TYPE
    @Test
    void returnsProblemDetailsFor401_403_405_415() throws Exception {
        MvcResult unauth = mockMvc.perform(get(FIXTURE_BASE + "/unauthenticated"))
            .andExpect(status().isUnauthorized())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andReturn();
        assertProblemEnvelope(unauth, ApiErrorCode.UNAUTHENTICATED, FIXTURE_BASE + "/unauthenticated");

        MvcResult forbidden = mockMvc.perform(get(FIXTURE_BASE + "/forbidden"))
            .andExpect(status().isForbidden())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andReturn();
        assertProblemEnvelope(forbidden, ApiErrorCode.FORBIDDEN, FIXTURE_BASE + "/forbidden");

        MvcResult methodNotAllowed = mockMvc.perform(delete(FIXTURE_BASE + "/forbidden"))
            .andExpect(status().isMethodNotAllowed())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andReturn();
        assertProblemEnvelope(methodNotAllowed, ApiErrorCode.METHOD_NOT_ALLOWED, FIXTURE_BASE + "/forbidden");
        assertThat(methodNotAllowed.getResponse().getHeader(HttpHeaders.ALLOW))
            .isNotBlank()
            .contains("GET");

        MvcResult unsupportedMedia = mockMvc.perform(post(FIXTURE_BASE + "/validate-body")
                .contentType(MediaType.TEXT_PLAIN)
                .content("plain text"))
            .andExpect(status().isUnsupportedMediaType())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andReturn();
        assertProblemEnvelope(unsupportedMedia, ApiErrorCode.UNSUPPORTED_MEDIA_TYPE, FIXTURE_BASE + "/validate-body");
    }

    // S3-05: 404 RESOURCE_NOT_FOUND anti-IDOR indistinguishability + NoResourceFoundException
    @Test
    void returnsIndistinguishableAntiIdorNotFoundAndHandlesUnknownRoutes() throws Exception {
        MvcResult missingResource = mockMvc.perform(get(FIXTURE_BASE + "/not-found"))
            .andExpect(status().isNotFound())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andReturn();
        MvcResult foreignTenantResource = mockMvc.perform(get(FIXTURE_BASE + "/not-found-foreign"))
            .andExpect(status().isNotFound())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andReturn();

        JsonNode missingBody = assertProblemEnvelope(missingResource, ApiErrorCode.RESOURCE_NOT_FOUND, FIXTURE_BASE + "/not-found");
        JsonNode foreignBody = assertProblemEnvelope(foreignTenantResource, ApiErrorCode.RESOURCE_NOT_FOUND, FIXTURE_BASE + "/not-found-foreign");

        assertThat(missingBody.get("status").asInt()).isEqualTo(foreignBody.get("status").asInt());
        assertThat(missingBody.get("type").asString()).isEqualTo(foreignBody.get("type").asString());
        assertThat(missingBody.get("title").asString()).isEqualTo(foreignBody.get("title").asString());
        assertThat(missingBody.get("code").asString()).isEqualTo(foreignBody.get("code").asString());
        assertThat(missingBody.get("detail").asString()).isEqualTo(foreignBody.get("detail").asString());

        String unknownPath = "/api/v1/nonexistent-phase3-route";
        MvcResult unknownRoute = mockMvc.perform(get(unknownPath))
            .andExpect(status().isNotFound())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andReturn();
        assertProblemEnvelope(unknownRoute, ApiErrorCode.RESOURCE_NOT_FOUND, unknownPath);
    }

    // S3-06: 409 conflicts
    @Test
    void returnsProblemDetailsForAll409Conflicts() throws Exception {
        assertConflictEndpoint("/conflict-version", ApiErrorCode.RESOURCE_VERSION_CONFLICT);
        assertConflictEndpoint("/conflict-capacity", ApiErrorCode.WORKSPACE_CAPACITY_EXCEEDED);
        assertConflictEndpoint("/conflict-idempotency", ApiErrorCode.IDEMPOTENCY_KEY_CONFLICT);
        assertConflictEndpoint("/conflict-generic", ApiErrorCode.CONFLICT);
    }

    // S3-07: 422 BUSINESS_RULE_VIOLATION (with and without fieldErrors) and 429 RATE_LIMIT_EXCEEDED
    @Test
    void returnsProblemDetailsFor422WithAndWithoutFieldErrorsAnd429() throws Exception {
        MvcResult withFields = mockMvc.perform(get(FIXTURE_BASE + "/business-rule-fields"))
            .andExpect(status().is(422))
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andReturn();
        JsonNode withFieldsBody = assertProblemEnvelope(
            withFields,
            ApiErrorCode.BUSINESS_RULE_VIOLATION,
            FIXTURE_BASE + "/business-rule-fields"
        );
        assertThat(withFieldsBody.has("fieldErrors")).isTrue();
        assertThat(withFieldsBody.get("fieldErrors").size()).isEqualTo(1);
        assertThat(withFieldsBody.get("fieldErrors").get(0).get("field").asString()).isEqualTo("dueDate");

        MvcResult withoutFields = mockMvc.perform(get(FIXTURE_BASE + "/business-rule-plain"))
            .andExpect(status().is(422))
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andReturn();
        JsonNode withoutFieldsBody = assertProblemEnvelope(
            withoutFields,
            ApiErrorCode.BUSINESS_RULE_VIOLATION,
            FIXTURE_BASE + "/business-rule-plain"
        );
        assertThat(withoutFieldsBody.has("fieldErrors")).isFalse();

        MvcResult rateLimited = mockMvc.perform(get(FIXTURE_BASE + "/rate-limit"))
            .andExpect(status().isTooManyRequests())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andReturn();
        assertProblemEnvelope(rateLimited, ApiErrorCode.RATE_LIMIT_EXCEEDED, FIXTURE_BASE + "/rate-limit");
    }

    // S3-08: 500 INTERNAL_SERVER_ERROR for RuntimeException and DataIntegrityViolationException (zero leak)
    @Test
    void redactsUnexpectedRuntimeAndPersistenceExceptionsWithoutLeakingInternals() throws Exception {
        MvcResult unexpected = mockMvc.perform(get(FIXTURE_BASE + "/unexpected-error"))
            .andExpect(status().isInternalServerError())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andReturn();
        String unexpectedRaw = unexpected.getResponse().getContentAsString();
        JsonNode unexpectedBody = assertProblemEnvelope(
            unexpected,
            ApiErrorCode.INTERNAL_SERVER_ERROR,
            FIXTURE_BASE + "/unexpected-error"
        );
        assertThat(unexpectedBody.has("fieldErrors")).isFalse();
        assertThat(unexpectedRaw)
            .doesNotContain("SELECT")
            .doesNotContain("Hibernate")
            .doesNotContain("gsk_live")
            .doesNotContain("NullPointerException")
            .doesNotContain("java.lang");

        MvcResult dataAccess = mockMvc.perform(get(FIXTURE_BASE + "/data-access-error"))
            .andExpect(status().isInternalServerError())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andReturn();
        String dataAccessRaw = dataAccess.getResponse().getContentAsString();
        JsonNode dataAccessBody = assertProblemEnvelope(
            dataAccess,
            ApiErrorCode.INTERNAL_SERVER_ERROR,
            FIXTURE_BASE + "/data-access-error"
        );
        assertThat(dataAccessBody.has("fieldErrors")).isFalse();
        assertThat(dataAccessRaw)
            .doesNotContain("SQL")
            .doesNotContain("uq_users_email")
            .doesNotContain("duplicate key")
            .doesNotContain("JDBC")
            .doesNotContain("Hibernate")
            .doesNotContain("insert into");
    }

    // S3-09: 501 PROVIDER_NOT_IMPLEMENTED and 502 UPSTREAM_SERVICE_ERROR (with SensitiveDataRedactor)
    @Test
    void returns501ProviderNotImplementedAndRedacted502UpstreamError() throws Exception {
        MvcResult notImplemented = mockMvc.perform(get(FIXTURE_BASE + "/provider-not-implemented"))
            .andExpect(status().isNotImplemented())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andReturn();
        assertProblemEnvelope(notImplemented, ApiErrorCode.PROVIDER_NOT_IMPLEMENTED, FIXTURE_BASE + "/provider-not-implemented");

        MvcResult upstream = mockMvc.perform(get(FIXTURE_BASE + "/upstream-error"))
            .andExpect(status().isBadGateway())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andReturn();
        String rawUpstream = upstream.getResponse().getContentAsString();
        JsonNode upstreamBody = assertProblemEnvelope(
            upstream,
            ApiErrorCode.UPSTREAM_SERVICE_ERROR,
            FIXTURE_BASE + "/upstream-error"
        );
        assertThat(upstreamBody.get("detail").asString()).contains(SensitiveDataRedactor.REDACTED_PLACEHOLDER);
        assertThat(rawUpstream)
            .doesNotContain("gsk_live_LEAKED_KEY_99999")
            .doesNotContain("eyJhbGciOi.eyJzdWIiOi.sig12345");
    }

    @Test
    void logsCauseTypeWithoutLeakingCauseSecretOn5xxTagsflowException() throws Exception {
        Logger handlerLogger = (Logger) LoggerFactory.getLogger(GlobalProblemDetailsExceptionHandler.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        handlerLogger.addAppender(appender);
        try {
            MvcResult result = mockMvc.perform(get(FIXTURE_BASE + "/upstream-error-with-cause"))
                .andExpect(status().isBadGateway())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andReturn();

            assertProblemEnvelope(result, ApiErrorCode.UPSTREAM_SERVICE_ERROR, FIXTURE_BASE + "/upstream-error-with-cause");
            assertThat(result.getResponse().getContentAsString()).doesNotContain("gsk_live_CAUSE_SECRET_777");

            List<String> loggedMessages = appender.list.stream()
                .map(ILoggingEvent::getFormattedMessage)
                .toList();
            assertThat(loggedMessages)
                .anyMatch(msg -> msg.contains("errorCode=UPSTREAM_SERVICE_ERROR")
                    && msg.contains("causeType=IllegalStateException"));
            assertThat(loggedMessages)
                .noneMatch(msg -> msg.contains("gsk_live_CAUSE_SECRET_777"));
        } finally {
            handlerLogger.detachAppender(appender);
            appender.stop();
        }
    }

    // S3-10: X-Correlation-Id propagation/generation consistency & instance omitting query string
    @Test
    void propagatesOrGeneratesConsistentCorrelationIdAndOmitsQueryStringFromInstance() throws Exception {
        String incomingCorrelationId = "phase3-trace-001";
        MvcResult propagated = mockMvc.perform(get(FIXTURE_BASE + "/not-found")
                .queryParam("token", "eyJsecretTokenValue")
                .queryParam("code", "auth-code-999")
                .header(CorrelationContext.CORRELATION_ID_HEADER, incomingCorrelationId))
            .andExpect(status().isNotFound())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andReturn();

        JsonNode propagatedBody = assertProblemEnvelope(propagated, ApiErrorCode.RESOURCE_NOT_FOUND, FIXTURE_BASE + "/not-found");
        assertThat(propagated.getResponse().getHeader(CorrelationContext.CORRELATION_ID_HEADER)).isEqualTo(incomingCorrelationId);
        assertThat(propagatedBody.get("correlationId").asString()).isEqualTo(incomingCorrelationId);
        assertThat(propagatedBody.get("instance").asString())
            .isEqualTo(FIXTURE_BASE + "/not-found")
            .doesNotContain("?")
            .doesNotContain("token")
            .doesNotContain("eyJsecretTokenValue")
            .doesNotContain("auth-code-999");

        MvcResult generated = mockMvc.perform(get(FIXTURE_BASE + "/not-found"))
            .andExpect(status().isNotFound())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andReturn();
        String headerCorrelationId = generated.getResponse().getHeader(CorrelationContext.CORRELATION_ID_HEADER);
        JsonNode generatedBody = assertProblemEnvelope(generated, ApiErrorCode.RESOURCE_NOT_FOUND, FIXTURE_BASE + "/not-found");
        assertThat(headerCorrelationId).isNotBlank();
        assertThat(UUID.fromString(headerCorrelationId)).isNotNull();
        assertThat(generatedBody.get("correlationId").asString()).isEqualTo(headerCorrelationId);
    }

    @Test
    void stripsServletMatrixParametersAndRedactsSecretsFromInstance() throws Exception {
        String jsessionSecret = "SUPER_SECRET_SESSION";
        MvcResult jsessionResult = mockMvc.perform(get(FIXTURE_BASE + "/not-found;jsessionid=" + jsessionSecret))
            .andExpect(status().isNotFound())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andReturn();
        String jsessionRaw = jsessionResult.getResponse().getContentAsString();
        JsonNode jsessionBody = assertProblemEnvelope(jsessionResult, ApiErrorCode.RESOURCE_NOT_FOUND, FIXTURE_BASE + "/not-found");
        assertThat(jsessionBody.get("instance").asString())
            .isEqualTo(FIXTURE_BASE + "/not-found")
            .doesNotContain(";")
            .doesNotContain("jsessionid");
        assertThat(jsessionRaw)
            .doesNotContain(jsessionSecret)
            .doesNotContain("jsessionid");

        String tokenSecret = "gsk_live_SECRET_9999";
        MvcResult tokenResult = mockMvc.perform(get(FIXTURE_BASE + "/not-found;token=" + tokenSecret))
            .andExpect(status().isNotFound())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andReturn();
        String tokenRaw = tokenResult.getResponse().getContentAsString();
        JsonNode tokenBody = assertProblemEnvelope(tokenResult, ApiErrorCode.RESOURCE_NOT_FOUND, FIXTURE_BASE + "/not-found");
        assertThat(tokenBody.get("instance").asString())
            .isEqualTo(FIXTURE_BASE + "/not-found")
            .doesNotContain(";")
            .doesNotContain("token");
        assertThat(tokenRaw)
            .doesNotContain(tokenSecret)
            .doesNotContain("gsk_live");
    }

    @Test
    void omitsInstanceCleanlyWhenRequestUriIsUnparseableOrContainsRedactedSecret() {
        MockHttpServletRequest invalidUriRequest = new MockHttpServletRequest("GET", "/api/v1/invalid uri with spaces");
        ResponseEntity<ProblemDetail> invalidUriResponse = problemDetailFactory.create(
            ApiErrorCode.RESOURCE_NOT_FOUND,
            "Not found.",
            invalidUriRequest
        );
        assertThat(invalidUriResponse.getBody()).isNotNull();
        assertThat(invalidUriResponse.getBody().getInstance()).isNull();

        MockHttpServletRequest secretInPathRequest = new MockHttpServletRequest("GET", "/api/v1/keys/gsk_live_SECRET_9999");
        ResponseEntity<ProblemDetail> secretInPathResponse = problemDetailFactory.create(
            ApiErrorCode.RESOURCE_NOT_FOUND,
            "Not found.",
            secretInPathRequest
        );
        assertThat(secretInPathResponse.getBody()).isNotNull();
        assertThat(secretInPathResponse.getBody().getInstance()).isNull();
    }

    private void assertConflictEndpoint(String suffix, ApiErrorCode expectedCode) throws Exception {
        MvcResult result = mockMvc.perform(get(FIXTURE_BASE + suffix))
            .andExpect(status().isConflict())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andReturn();
        assertProblemEnvelope(result, expectedCode, FIXTURE_BASE + suffix);
    }

    private JsonNode assertProblemEnvelope(MvcResult result, ApiErrorCode expectedCode, String expectedInstance) throws Exception {
        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        assertThat(body.get("type").asString()).isEqualTo(expectedCode.typeUri().toString());
        assertThat(body.get("title").asString()).isEqualTo(expectedCode.defaultTitle());
        assertThat(body.get("status").asInt()).isEqualTo(expectedCode.httpStatus());
        assertThat(body.get("detail").asString()).isNotBlank();
        assertThat(body.get("instance").asString()).isEqualTo(expectedInstance);
        assertThat(body.get("code").asString()).isEqualTo(expectedCode.name());
        String headerCorrelationId = result.getResponse().getHeader(CorrelationContext.CORRELATION_ID_HEADER);
        assertThat(body.get("correlationId").asString())
            .isNotBlank()
            .isEqualTo(headerCorrelationId);
        return body;
    }

    @RestController
    @RequestMapping(FIXTURE_BASE)
    static class ProblemFixtureController {

        private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

        @PostMapping(value = "/validate-body", consumes = MediaType.APPLICATION_JSON_VALUE)
        String validateBody(@Valid @RequestBody ValidationPayload payload) {
            return payload.name();
        }

        @GetMapping("/validate-param")
        String validateParam(@RequestParam @Min(1) int limit) {
            return String.valueOf(limit);
        }

        @PostMapping(value = "/validate-batch", consumes = MediaType.APPLICATION_JSON_VALUE)
        String validateBatch(@RequestBody @Valid List<ValidationPayload> items) {
            return String.valueOf(items.size());
        }

        @GetMapping("/constraint-violation")
        String triggerConstraintViolation() {
            ValidationPayload invalid = new ValidationPayload("ok", "gsk_live_CONSTRAINT_SECRET_9999");
            Set<ConstraintViolation<ValidationPayload>> violations = validator.validate(invalid);
            throw new ConstraintViolationException("Constraint violation", violations);
        }

        @GetMapping("/items/{id}")
        String getItem(@PathVariable UUID id) {
            return id.toString();
        }

        @GetMapping("/missing-param")
        String missingParam(@RequestParam String workspaceId) {
            return workspaceId;
        }

        @GetMapping("/missing-header")
        String missingHeader(@RequestHeader("Idempotency-Key") String idempotencyKey) {
            return idempotencyKey;
        }

        @GetMapping("/unauthenticated")
        String unauthenticated() {
            throw TagsflowException.unauthenticated("Authentication is required.");
        }

        @GetMapping("/forbidden")
        String forbidden() {
            throw TagsflowException.forbidden("You do not have permission to perform this action.");
        }

        @GetMapping("/not-found")
        String notFound() {
            throw TagsflowException.notFound("The requested resource was not found.");
        }

        @GetMapping("/not-found-foreign")
        String notFoundForeignTenant() {
            throw TagsflowException.notFound("The requested resource was not found.");
        }

        @GetMapping("/conflict-version")
        String conflictVersion() {
            throw TagsflowException.versionConflict("The resource was modified by another request.");
        }

        @GetMapping("/conflict-capacity")
        String conflictCapacity() {
            throw TagsflowException.workspaceCapacityExceeded("Workspace member capacity limit has been reached.");
        }

        @GetMapping("/conflict-idempotency")
        String conflictIdempotency() {
            throw TagsflowException.idempotencyKeyConflict("Idempotency key was already used with a different request.");
        }

        @GetMapping("/conflict-generic")
        String conflictGeneric() {
            throw TagsflowException.conflict("Resource state conflict.");
        }

        @GetMapping("/business-rule-fields")
        String businessRuleWithFields() {
            throw TagsflowException.domainValidation(
                "Business rule validation failed.",
                List.of(new FieldViolation("dueDate", "Due date cannot be earlier than start date.", "DATE_RANGE_INVALID"))
            );
        }

        @GetMapping("/business-rule-plain")
        String businessRulePlain() {
            throw TagsflowException.domainValidation("Subtasks cannot be nested beyond one level.");
        }

        @GetMapping("/rate-limit")
        String rateLimit() {
            throw TagsflowException.rateLimitExceeded("Too many requests. Please retry later.");
        }

        @GetMapping("/unexpected-error")
        String unexpectedError() {
            throw new RuntimeException("NullPointerException at Hibernate org.hibernate.SQL: SELECT * FROM users WHERE api_key=gsk_live_SECRET1234");
        }

        @GetMapping("/data-access-error")
        String dataAccessError() {
            throw new DataIntegrityViolationException(
                "could not execute statement [ERROR: duplicate key value violates unique constraint \"uq_users_email\"]; SQL [insert into users ...]; JDBC Hibernate"
            );
        }

        @GetMapping("/provider-not-implemented")
        String providerNotImplemented() {
            throw TagsflowException.providerNotImplemented("AI provider 'openai' is not implemented in Cloud MVP.");
        }

        @GetMapping("/upstream-error")
        String upstreamError() {
            throw TagsflowException.upstreamError(
                "Upstream provider failed with key gsk_live_LEAKED_KEY_99999 and Bearer eyJhbGciOi.eyJzdWIiOi.sig12345"
            );
        }

        @GetMapping("/upstream-error-with-cause")
        String upstreamErrorWithCause() {
            throw TagsflowException.upstreamError(
                "Upstream provider temporarily unavailable.",
                new IllegalStateException("Raw upstream payload with gsk_live_CAUSE_SECRET_777")
            );
        }
    }

    record ValidationPayload(
        @NotBlank(message = "Name must not be blank.")
        String name,
        @Size(max = 10, message = "API key format is invalid.")
        @Pattern(regexp = "^[a-zA-Z0-9_-]+$", message = "API key contains invalid characters.")
        String apiKey
    ) {
    }
}
