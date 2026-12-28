package com.feedback.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.feedback.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class CrossCollegeAccessIntegrationTest extends IntegrationTestSupport {

    @Test
    void collegeAdminCannotReadOrChangeAnotherCollegesData() throws Exception {
        String superToken = loginSuperAdmin();

        UUID collegeA = uuid(createCollege(superToken, "col-a", "College A", "a@col.edu").data(), "id");
        UUID collegeB = uuid(createCollege(superToken, "col-b", "College B", "b@col.edu").data(), "id");
        String adminA = createAndLoginCollegeAdmin(superToken, collegeA, "admin-a@col.edu");
        String adminB = createAndLoginCollegeAdmin(superToken, collegeB, "admin-b@col.edu");

        // College A builds and publishes a form and receives one public response.
        JsonNode formA = createForm(adminA, "College A Feedback");
        UUID formAId = uuid(formA, "id");
        String publicTokenA = formA.get("publicToken").asText();
        UUID questionAId = uuid(addQuestion(adminA, formAId, starRatingQuestion("Rate College A")), "id");
        publishForm(adminA, formAId);

        submitFeedback(publicTokenA, Map.of("answers", List.of(ratingAnswer(questionAId, 4))), 201);

        ApiResult responsesA = doGet("/api/admin/feedback-responses?formId=" + formAId, adminA, 200);
        assertThat(responsesA.data().get("totalElements").asLong()).isEqualTo(1);
        UUID responseAId = uuid(responsesA.data().get("content").get(0), "id");

        // ---- College B cannot read or modify any of College A's forms, questions or responses ----
        doGet("/api/admin/feedback-forms/" + formAId, adminB, 404);
        doPut("/api/admin/feedback-forms/" + formAId, adminB, Map.of("title", "Hijacked"), 404);
        doDelete("/api/admin/feedback-forms/" + formAId, adminB, 404);
        doPatch("/api/admin/feedback-forms/" + formAId + "/publish", adminB, Map.of("published", true), 404);
        doPatch("/api/admin/feedback-forms/" + formAId + "/status", adminB, Map.of("status", "CLOSED"), 404);
        doGet("/api/admin/feedback-forms/" + formAId + "/public-link", adminB, 404);
        doGet("/api/admin/feedback-forms/" + formAId + "/responses", adminB, 404);
        doGet("/api/admin/feedback-forms/" + formAId + "/questions", adminB, 404);
        doPost("/api/admin/feedback-forms/" + formAId + "/questions", adminB,
                shortTextQuestion("Injected question", true), 404);
        doPut("/api/admin/questions/" + questionAId, adminB, shortTextQuestion("Changed question", true), 404);
        doDelete("/api/admin/questions/" + questionAId, adminB, 404);
        doGet("/api/admin/feedback-responses/" + responseAId, adminB, 404);
        doGet("/api/admin/feedback-responses?formId=" + formAId, adminB, 404);
        doGet("/api/admin/reports/feedback/" + formAId + "/pdf", adminB, 404);
        doGet("/api/admin/reports/responses/pdf?formId=" + formAId, adminB, 404);

        // lists and analytics of College B are empty and never include College A's data
        ApiResult formsB = doGet("/api/admin/feedback-forms", adminB, 200);
        assertThat(formsB.data().get("totalElements").asLong()).isZero();

        ApiResult searchB = doGet("/api/admin/feedback-forms?search=College A", adminB, 200);
        assertThat(searchB.data().get("totalElements").asLong()).isZero();

        ApiResult responsesB = doGet("/api/admin/feedback-responses", adminB, 200);
        assertThat(responsesB.data().get("totalElements").asLong()).isZero();

        ApiResult searchResponsesB = doGet("/api/admin/feedback-responses?search=college", adminB, 200);
        assertThat(searchResponsesB.data().get("totalElements").asLong()).isZero();

        ApiResult dashboardB = doGet("/api/admin/dashboard", adminB, 200);
        assertThat(dashboardB.data().get("totalForms").asLong()).isZero();
        assertThat(dashboardB.data().get("publishedForms").asLong()).isZero();
        assertThat(dashboardB.data().get("totalResponses").asLong()).isZero();
        assertThat(dashboardB.data().get("averageRating").asDouble()).isZero();

        ApiResult analyticsB = doGet("/api/admin/analytics/dashboard", adminB, 200);
        assertThat(analyticsB.data().get("totalForms").asLong()).isZero();

        ApiResult summaryB = doGet("/api/admin/analytics/feedback-summary", adminB, 200);
        assertThat(summaryB.data().get("totalResponses").asLong()).isZero();
        assertThat(summaryB.data().get("totalForms").asLong()).isZero();

        ApiResult summaryFormB = doGet("/api/admin/analytics/feedback-summary?formId=" + formAId, adminB, 404);
        assertThat(summaryFormB.body().get("success").asBoolean()).isFalse();

        ApiResult performanceB = doGet("/api/admin/analytics/form-performance", adminB, 200);
        assertThat(performanceB.data().size()).isZero();

        // College A's data is untouched and still visible to College A
        ApiResult formAForA = doGet("/api/admin/feedback-forms/" + formAId, adminA, 200);
        assertThat(formAForA.data().get("title").asText()).isEqualTo("College A Feedback");
        assertThat(formAForA.data().get("status").asText()).isEqualTo("PUBLISHED");
        assertThat(formAForA.data().get("questions").size()).isEqualTo(1);

        ApiResult responseAForA = doGet("/api/admin/feedback-responses/" + responseAId, adminA, 200);
        assertThat(responseAForA.data().get("collegeId").asText()).isEqualTo(collegeA.toString());
        assertThat(responseAForA.data().get("answers").size()).isEqualTo(1);
        assertThat(responseAForA.data().get("answers").get(0).get("questionText").asText()).isEqualTo("Rate College A");
        assertThat(responseAForA.data().get("answers").get(0).get("ratingValue").asDouble()).isEqualTo(4.0);

        ApiResult dashboardA = doGet("/api/admin/dashboard", adminA, 200);
        assertThat(dashboardA.data().get("totalForms").asLong()).isEqualTo(1);
        assertThat(dashboardA.data().get("totalResponses").asLong()).isEqualTo(1);
        assertThat(dashboardA.data().get("averageRating").asDouble()).isEqualTo(4.0);
    }

    @Test
    void rolePermissionsAreEnforcedByTheSecurityLayer() throws Exception {
        String superToken = loginSuperAdmin();
        UUID collegeId = uuid(createCollege(superToken, "perm-col", "Permission College", "perm@col.edu").data(), "id");
        String adminToken = createAndLoginCollegeAdmin(superToken, collegeId, "perm-admin@col.edu");

        // Super admin cannot use college-admin APIs.
        doGet("/api/admin/dashboard", superToken, 403);
        doGet("/api/admin/feedback-forms", superToken, 403);
        doPost("/api/admin/feedback-forms", superToken, Map.of("title", "Super admin form"), 403);
        doGet("/api/admin/feedback-responses", superToken, 403);
        doGet("/api/admin/analytics/dashboard", superToken, 403);
        doGet("/api/admin/reports/responses/pdf", superToken, 403);

        // College admin cannot use super-admin APIs.
        doGet("/api/superadmin/dashboard", adminToken, 403);
        doPost("/api/superadmin/colleges", adminToken,
                Map.of("name", "Nope", "code", "NOPE", "email", "nope@col.edu"), 403);

        // Anonymous callers are rejected on both admin areas.
        doGet("/api/admin/dashboard", null, 401);
        doGet("/api/admin/feedback-forms", null, 401);
        doGet("/api/admin/feedback-responses", null, 401);
        doGet("/api/superadmin/colleges", null, 401);
        doGet("/api/admin/dashboard", "invalid.jwt.value", 401);
    }

    @Test
    void publishedFormOfInactiveCollegeIsNotPubliclyAvailable() throws Exception {
        String superToken = loginSuperAdmin();
        UUID collegeId = uuid(createCollege(superToken, "inact-col", "Inactive College", "inact@col.edu").data(), "id");
        String adminToken = createAndLoginCollegeAdmin(superToken, collegeId, "inact-admin@col.edu");

        JsonNode form = createForm(adminToken, "Campus Poll");
        UUID formId = uuid(form, "id");
        String publicToken = form.get("publicToken").asText();
        UUID questionId = uuid(addQuestion(adminToken, formId, shortTextQuestion("How are you?", true)), "id");
        publishForm(adminToken, formId);

        // Available while the college is active.
        ApiResult publicForm = doGet("/api/public/feedback/" + publicToken, null, 200);
        assertThat(publicForm.data().get("collegeName").asText()).isEqualTo("Inactive College");
        assertThat(publicForm.data().get("questions").size()).isEqualTo(1);
        doGet("/api/admin/dashboard", adminToken, 200);

        // Deactivate the college.
        doPatch("/api/superadmin/colleges/" + collegeId + "/status", superToken, Map.of("status", "INACTIVE"), 200);

        // Public form is hidden and submissions are rejected.
        doGet("/api/public/feedback/" + publicToken, null, 404);
        doPost("/api/public/feedback/" + publicToken + "/submit", null,
                Map.of("answers", List.of(answer(questionId, "Hello"))), 404);

        // Existing admin token is rejected and a fresh login is forbidden.
        doGet("/api/admin/dashboard", adminToken, 401);
        doGet("/api/admin/feedback-forms/" + formId, adminToken, 401);
        ApiResult loginBlocked = doPost("/api/auth/login", null,
                Map.of("email", "inact-admin@col.edu", "password", "Admin@12345"), 403);
        assertThat(loginBlocked.body().get("message").asText()).containsIgnoringCase("college account is inactive");
    }

    @Test
    void publicApiOnlyExposesPublishedFormsAndNeverResponseData() throws Exception {
        String superToken = loginSuperAdmin();
        UUID collegeId = uuid(createCollege(superToken, "pub-col", "Public College", "pub@col.edu").data(), "id");
        String adminToken = createAndLoginCollegeAdmin(superToken, collegeId, "pub-admin@col.edu");

        JsonNode form = createForm(adminToken, "Draft Only Survey");
        UUID formId = uuid(form, "id");
        String publicToken = form.get("publicToken").asText();
        UUID questionId = uuid(addQuestion(adminToken, formId, shortTextQuestion("Your opinion", true)), "id");

        // Draft forms are not reachable through public APIs.
        doGet("/api/public/feedback/" + publicToken, null, 404);
        doPost("/api/public/feedback/" + publicToken + "/submit", null,
                Map.of("answers", List.of(answer(questionId, "Should fail"))), 404);
        doGet("/api/public/feedback/does-not-exist", null, 404);

        publishForm(adminToken, formId);
        doGet("/api/public/feedback/" + publicToken, null, 200);
        submitFeedback(publicToken, Map.of("answers", List.of(answer(questionId, "Nice campus"))), 201);

        // Public callers can never list or read submitted feedback.
        doGet("/api/public/feedback/" + publicToken + "/responses", null, 404);
        doGet("/api/public/feedback", null, 404);
        doGet("/api/public/feedback/" + publicToken + "/submissions", null, 404);

        // The college admin can read exactly one stored response.
        ApiResult responses = doGet("/api/admin/feedback-responses?formId=" + formId, adminToken, 200);
        assertThat(responses.data().get("totalElements").asLong()).isEqualTo(1);
    }
}
