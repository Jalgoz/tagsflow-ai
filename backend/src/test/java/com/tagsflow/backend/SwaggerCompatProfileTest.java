package com.tagsflow.backend;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = TestAutoConfigExclusions.EXCLUDE_PERSISTENCE_AUTO_CONFIG)
@ActiveProfiles("compat")
@AutoConfigureMockMvc
class SwaggerCompatProfileTest {

    private static final String API_DOCS_PATH = "/v3/api-docs";
    private static final String SWAGGER_UI_PATH = "/swagger-ui/index.html";
    private static final String FORBIDDEN_BUSINESS_PREFIX = "/api/v1";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void servesOpenApi31DocumentWithoutBusinessEndpointsInCompatProfile() throws Exception {
        MvcResult result = mockMvc.perform(get(API_DOCS_PATH))
            .andExpect(status().isOk())
            .andReturn();

        JsonNode document = objectMapper.readTree(result.getResponse().getContentAsString());
        assertThat(document.path("openapi").asString()).startsWith("3.1.");

        JsonNode paths = document.path("paths");
        if (!paths.isMissingNode() && paths.isObject()) {
            assertThat(paths.propertyNames())
                .noneMatch(path -> path.startsWith(FORBIDDEN_BUSINESS_PREFIX));
        }
    }

    @Test
    void servesSwaggerUiInCompatProfile() throws Exception {
        MvcResult result = mockMvc.perform(get(SWAGGER_UI_PATH))
            .andExpect(status().isOk())
            .andReturn();

        assertThat(result.getResponse().getContentAsString())
            .containsIgnoringCase("swagger");
    }
}
