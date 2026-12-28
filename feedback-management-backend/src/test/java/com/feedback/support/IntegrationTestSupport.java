package com.feedback.support;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Assertions;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Base class for full-stack integration tests. Every test runs against the real
 * Spring context, security filter chain, services and repositories on an in-memory
 * H2 database (PostgreSQL compatibility mode) with the Flyway migrations applied.
 * Every HTTP call commits in its own transaction, exactly like in production.
 * Each test creates its own college with unique codes and emails, so tests do
 * not depend on each other's data.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class IntegrationTestSupport {

    protected static final String SUPER_ADMIN_EMAIL = "superadmin@test.com";
    protected static final String SUPER_ADMIN_PASSWORD = "SuperAdmin@123";
    protected static final String FRONTEND_URL = "http://localhost:5173";

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected ObjectMapper objectMapper;

    protected record ApiResult(int status, JsonNode body, MvcResult raw) {

        public JsonNode data() {
            return body == null ? null : body.get("data");
        }
    }

    /**
     * Performs the request, checks the HTTP status and the standard envelope fields.
     */
    protected ApiResult exchange(MockHttpServletRequestBuilder builder, int expectedStatus) throws Exception {
        MvcResult result = mockMvc.perform(builder).andReturn();
        String content = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        int actualStatus = result.getResponse().getStatus();
        assertThat(actualStatus)
                .as("HTTP status for %s %s (body: %s)",
                        result.getRequest().getMethod(), result.getRequest().getRequestURI(), content)
                .isEqualTo(expectedStatus);

        JsonNode body = null;
        if (content != null && content.trim().startsWith("{")) {
            body = objectMapper.readTree(content);
            assertThat(body.has("success")).as("envelope has 'success'").isTrue();
            assertThat(body.has("message")).as("envelope has 'message'").isTrue();
            assertThat(body.has("timestamp")).as("envelope has 'timestamp'").isTrue();
            assertThat(body.get("success").asBoolean()).isEqualTo(expectedStatus < 400);
            assertThat(body.get("timestamp").asText()).isNotBlank();
        }
        return new ApiResult(actualStatus, body, result);
    }

    protected ApiResult doGet(String url, String token, int expectedStatus) throws Exception {
        return exchange(withToken(MockMvcRequestBuilders.get(url), token), expectedStatus);
    }

    protected ApiResult doPost(String url, String token, Object body, int expectedStatus) throws Exception {
        return exchange(withJson(withToken(MockMvcRequestBuilders.post(url), token), body), expectedStatus);
    }

    protected ApiResult doPut(String url, String token, Object body, int expectedStatus) throws Exception {
        return exchange(withJson(withToken(MockMvcRequestBuilders.put(url), token), body), expectedStatus);
    }

    protected ApiResult doPatch(String url, String token, Object body, int expectedStatus) throws Exception {
        return exchange(withJson(withToken(MockMvcRequestBuilders.patch(url), token), body), expectedStatus);
    }

    protected ApiResult doDelete(String url, String token, int expectedStatus) throws Exception {
        return exchange(withToken(MockMvcRequestBuilders.delete(url), token), expectedStatus);
    }

    private MockHttpServletRequestBuilder withToken(MockHttpServletRequestBuilder builder, String token) {
        if (token != null && !token.isBlank()) {
            builder.header("Authorization", "Bearer " + token);
        }
        return builder;
    }

    private MockHttpServletRequestBuilder withJson(MockHttpServletRequestBuilder builder, Object body) throws Exception {
        if (body != null) {
            builder.contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body));
        }
        return builder;
    }

    protected String login(String email, String password) throws Exception {
        ApiResult result = doPost("/api/auth/login", null, Map.of("email", email, "password", password), 200);
        String accessToken = result.data().get("accessToken").asText();
        assertThat(accessToken).isNotBlank();
        return accessToken;
    }

    protected String loginSuperAdmin() throws Exception {
        return login(SUPER_ADMIN_EMAIL, SUPER_ADMIN_PASSWORD);
    }

    protected ApiResult createCollege(String superToken, String code, String name, String email) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("name", name);
        body.put("code", code);
        body.put("email", email);
        body.put("city", "Indore");
        body.put("state", "Madhya Pradesh");
        body.put("country", "India");
        return doPost("/api/superadmin/colleges", superToken, body, 201);
    }

    protected JsonNode createAdmin(String superToken, UUID collegeId, String email, String password) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("collegeId", collegeId.toString());
        body.put("fullName", "Admin " + email);
        body.put("email", email);
        if (password != null) {
            body.put("password", password);
        }
        ApiResult result = doPost("/api/superadmin/admins", superToken, body, 201);
        return result.data();
    }

    protected String createAndLoginCollegeAdmin(String superToken, UUID collegeId, String email) throws Exception {
        createAdmin(superToken, collegeId, email, "Admin@12345");
        return login(email, "Admin@12345");
    }

    protected JsonNode createForm(String adminToken, String title) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("title", title);
        body.put("description", "Feedback form for " + title);
        return doPost("/api/admin/feedback-forms", adminToken, body, 201).data();
    }

    protected JsonNode addQuestion(String adminToken, UUID formId, Object body) throws Exception {
        return doPost("/api/admin/feedback-forms/" + formId + "/questions", adminToken, body, 201).data();
    }

    protected JsonNode publishForm(String adminToken, UUID formId) throws Exception {
        return doPatch("/api/admin/feedback-forms/" + formId + "/publish", adminToken, Map.of("published", true), 200).data();
    }

    protected ApiResult submitFeedback(String publicToken, Map<String, Object> body, int expectedStatus) throws Exception {
        return doPost("/api/public/feedback/" + publicToken + "/submit", null, body, expectedStatus);
    }

    protected static Map<String, Object> starRatingQuestion(String text) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("questionText", text);
        body.put("questionType", "STAR_RATING");
        body.put("required", true);
        return body;
    }

    protected static Map<String, Object> shortTextQuestion(String text, boolean required) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("questionText", text);
        body.put("questionType", "SHORT_TEXT");
        body.put("required", required);
        return body;
    }

    protected static List<Map<String, Object>> options(String... texts) {
        List<Map<String, Object>> options = new ArrayList<>();
        for (String text : texts) {
            options.add(Map.of("optionText", text));
        }
        return options;
    }

    protected static Map<String, Object> answer(UUID questionId, String answerText) {
        Map<String, Object> answer = new LinkedHashMap<>();
        answer.put("questionId", questionId.toString());
        if (answerText != null) {
            answer.put("answerText", answerText);
        }
        return answer;
    }

    protected static Map<String, Object> ratingAnswer(UUID questionId, double value) {
        Map<String, Object> answer = new LinkedHashMap<>();
        answer.put("questionId", questionId.toString());
        answer.put("numericValue", value);
        return answer;
    }

    protected static Map<String, Object> optionAnswer(UUID questionId, UUID... optionIds) {
        Map<String, Object> answer = new LinkedHashMap<>();
        answer.put("questionId", questionId.toString());
        List<String> ids = new ArrayList<>();
        for (UUID optionId : optionIds) {
            ids.add(optionId.toString());
        }
        answer.put("selectedOptionIds", ids);
        return answer;
    }

    protected static UUID uuid(JsonNode node, String field) {
        String value = node.get(field).asText();
        Assertions.assertNotNull(value);
        return UUID.fromString(value);
    }
}
