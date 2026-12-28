package com.feedback.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.feedback.support.IntegrationTestSupport;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.client.j2se.BufferedImageLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class FeedbackFlowIntegrationTest extends IntegrationTestSupport {

    @Test
    void collegeAdminBuildsPublishesAndReviewsFeedbackForm() throws Exception {
        String superToken = loginSuperAdmin();
        UUID collegeId = uuid(createCollege(superToken, "flow-col", "Flow College", "flow@col.edu").data(), "id");
        String adminToken = createAndLoginCollegeAdmin(superToken, collegeId, "flow-admin@col.edu");

        // ---- Create form ----
        Map<String, Object> formBody = new LinkedHashMap<>();
        formBody.put("title", "Semester Feedback 2026");
        formBody.put("description", "Tell us about your semester");
        formBody.put("allowAnonymous", true);
        formBody.put("successMessage", "Thanks for your feedback!");
        ApiResult formCreated = doPost("/api/admin/feedback-forms", adminToken, formBody, 201);
        JsonNode form = formCreated.data();
        UUID formId = uuid(form, "id");
        String publicToken = form.get("publicToken").asText();

        assertThat(form.get("status").asText()).isEqualTo("DRAFT");
        assertThat(publicToken).hasSize(32);
        assertThat(form.get("publicUrl").asText()).isEqualTo(FRONTEND_URL + "/feedback/" + publicToken);
        assertThat(form.get("collegeId").asText()).isEqualTo(collegeId.toString());
        assertThat(form.get("collegeName").asText()).isEqualTo("Flow College");
        assertThat(form.get("allowAnonymous").asBoolean()).isTrue();
        assertThat(form.get("questionCount").asInt()).isZero();

        // A college admin can create multiple forms.
        createForm(adminToken, "Library Survey");
        ApiResult pagedForms = doGet("/api/admin/feedback-forms?status=DRAFT&size=1", adminToken, 200);
        assertThat(pagedForms.data().get("totalElements").asLong()).isEqualTo(2);
        assertThat(pagedForms.data().get("content").size()).isEqualTo(1);
        assertThat(pagedForms.data().get("totalPages").asInt()).isEqualTo(2);

        ApiResult searchedForms = doGet("/api/admin/feedback-forms?search=library", adminToken, 200);
        assertThat(searchedForms.data().get("totalElements").asLong()).isEqualTo(1);
        assertThat(searchedForms.data().get("content").get(0).get("title").asText()).isEqualTo("Library Survey");

        // Update form
        ApiResult formUpdated = doPut("/api/admin/feedback-forms/" + formId, adminToken,
                Map.of("title", "Semester Feedback 2026", "description", "Updated description", "allowAnonymous", true), 200);
        assertThat(formUpdated.data().get("description").asText()).isEqualTo("Updated description");
        assertThat(formUpdated.data().get("successMessage").asText()).isEqualTo("Thank you for your feedback!");

        // A form without questions cannot be published.
        ApiResult publishWithoutQuestions = doPatch("/api/admin/feedback-forms/" + formId + "/publish",
                adminToken, Map.of("published", true), 400);
        assertThat(publishWithoutQuestions.body().get("message").asText()).contains("without questions");

        // Public link is not accessible yet.
        ApiResult linkBefore = doGet("/api/admin/feedback-forms/" + formId + "/public-link", adminToken, 200);
        assertThat(linkBefore.data().get("publiclyAccessible").asBoolean()).isFalse();
        assertThat(linkBefore.data().get("publicUrl").asText()).isEqualTo(FRONTEND_URL + "/feedback/" + publicToken);
        doGet("/api/public/feedback/" + publicToken, null, 404);

        // ---- Dynamic question builder ----
        ApiResult ratingCreated = doPost("/api/admin/feedback-forms/" + formId + "/questions", adminToken,
                Map.of("questionText", "How would you rate your overall experience?",
                        "questionType", "STAR_RATING", "required", true), 201);
        UUID ratingQId = uuid(ratingCreated.data(), "id");
        assertThat(ratingCreated.data().get("minValue").asInt()).isEqualTo(1);
        assertThat(ratingCreated.data().get("maxValue").asInt()).isEqualTo(5);
        assertThat(ratingCreated.data().get("displayOrder").asInt()).isEqualTo(1);
        assertThat(ratingCreated.data().get("formId").asText()).isEqualTo(formId.toString());

        ApiResult textCreated = doPost("/api/admin/feedback-forms/" + formId + "/questions", adminToken,
                Map.of("questionText", "What did you like the most?",
                        "questionType", "SHORT_TEXT", "required", true,
                        "minLength", 3, "maxLength", 100), 201);
        UUID textQId = uuid(textCreated.data(), "id");
        assertThat(textCreated.data().get("displayOrder").asInt()).isEqualTo(2);
        assertThat(textCreated.data().get("minLength").asInt()).isEqualTo(3);

        ApiResult choiceCreated = doPost("/api/admin/feedback-forms/" + formId + "/questions", adminToken,
                Map.of("questionText", "Which facility do you use the most?",
                        "questionType", "MULTIPLE_CHOICE", "required", false,
                        "options", options("Library", "Labs", "Cafeteria")), 201);
        UUID choiceQId = uuid(choiceCreated.data(), "id");
        JsonNode createdOptions = choiceCreated.data().get("options");
        assertThat(createdOptions.size()).isEqualTo(3);
        assertThat(createdOptions.get(0).get("optionText").asText()).isEqualTo("Library");
        assertThat(createdOptions.get(1).get("optionText").asText()).isEqualTo("Labs");

        // Invalid question definitions are rejected.
        doPost("/api/admin/feedback-forms/" + formId + "/questions", adminToken,
                Map.of("questionText", "Broken choice", "questionType", "MULTIPLE_CHOICE",
                        "options", options("Only one")), 400);
        doPost("/api/admin/feedback-forms/" + formId + "/questions", adminToken,
                Map.of("questionText", "Duplicate choice", "questionType", "DROPDOWN",
                        "options", options("Same", "same")), 400);
        doPost("/api/admin/feedback-forms/" + formId + "/questions", adminToken,
                Map.of("questionText", "   ", "questionType", "SHORT_TEXT"), 400);
        doPost("/api/admin/feedback-forms/" + formId + "/questions", adminToken,
                Map.of("questionText", "Missing type"), 400);

        // Add an optional question and delete it.
        ApiResult emailCreated = doPost("/api/admin/feedback-forms/" + formId + "/questions", adminToken,
                Map.of("questionText", "Your email (optional)", "questionType", "EMAIL", "required", false), 201);
        UUID emailQId = uuid(emailCreated.data(), "id");
        assertThat(emailCreated.data().get("displayOrder").asInt()).isEqualTo(4);
        doDelete("/api/admin/questions/" + emailQId, adminToken, 200);

        // Update a question (options are rebuilt from the request).
        ApiResult choiceUpdated = doPut("/api/admin/questions/" + choiceQId, adminToken,
                Map.of("questionText", "Which campus facility do you use the most?",
                        "questionType", "MULTIPLE_CHOICE", "required", false,
                        "options", options("Library", "Labs", "Cafeteria")), 200);
        assertThat(choiceUpdated.data().get("questionText").asText()).isEqualTo("Which campus facility do you use the most?");
        JsonNode updatedOptions = choiceUpdated.data().get("options");
        assertThat(updatedOptions.size()).isEqualTo(3);
        UUID libraryOptionId = uuid(updatedOptions.get(0), "id");
        UUID labsOptionId = uuid(updatedOptions.get(1), "id");

        // Question list is returned in display order.
        ApiResult questionList = doGet("/api/admin/feedback-forms/" + formId + "/questions", adminToken, 200);
        assertThat(questionList.data().size()).isEqualTo(3);
        assertThat(questionList.data().get(0).get("questionType").asText()).isEqualTo("STAR_RATING");
        assertThat(questionList.data().get(1).get("questionType").asText()).isEqualTo("SHORT_TEXT");
        assertThat(questionList.data().get(2).get("id").asText()).isEqualTo(choiceQId.toString());

        // Form detail includes the questions.
        ApiResult formDetail = doGet("/api/admin/feedback-forms/" + formId, adminToken, 200);
        assertThat(formDetail.data().get("questionCount").asInt()).isEqualTo(3);
        assertThat(formDetail.data().get("questions").size()).isEqualTo(3);

        // ---- Publish, public link and QR code ----
        ApiResult published = doPatch("/api/admin/feedback-forms/" + formId + "/publish",
                adminToken, Map.of("published", true), 200);
        assertThat(published.data().get("status").asText()).isEqualTo("PUBLISHED");
        assertThat(published.data().get("publishedAt").isNull()).isFalse();

        ApiResult link = doGet("/api/admin/feedback-forms/" + formId + "/public-link", adminToken, 200);
        assertThat(link.data().get("publiclyAccessible").asBoolean()).isTrue();
        assertThat(link.data().get("publicUrl").asText()).isEqualTo(FRONTEND_URL + "/feedback/" + publicToken);
        assertThat(link.data().get("publicToken").asText()).isEqualTo(publicToken);
        assertThat(link.data().get("qrCodeUrl").asText()).isEqualTo("/api/admin/feedback-forms/" + formId + "/qr");
        assertThat(link.data().get("qrDownloadUrl").asText()).isEqualTo("/api/admin/feedback-forms/" + formId + "/qr/download");

        MvcResult qr = mockMvc.perform(MockMvcRequestBuilders.get("/api/admin/feedback-forms/" + formId + "/qr")
                .header("Authorization", "Bearer " + adminToken)).andReturn();
        assertThat(qr.getResponse().getStatus()).isEqualTo(200);
        assertThat(qr.getResponse().getContentType()).contains("image/png");
        byte[] qrBytes = qr.getResponse().getContentAsByteArray();
        assertThat(qrBytes.length).isGreaterThan(200);
        assertThat(qrBytes[0]).isEqualTo((byte) 0x89);
        assertThat(new String(qrBytes, 1, 3, StandardCharsets.US_ASCII)).isEqualTo("PNG");
        BufferedImage qrImage = ImageIO.read(new ByteArrayInputStream(qrBytes));
        assertThat(qrImage).isNotNull();
        String decodedUrl = new QRCodeReader().decode(new BinaryBitmap(
                new HybridBinarizer(new BufferedImageLuminanceSource(qrImage)))).getText();
        assertThat(decodedUrl).isEqualTo(FRONTEND_URL + "/feedback/" + publicToken);

        MvcResult qrDownload = mockMvc.perform(MockMvcRequestBuilders.get("/api/admin/feedback-forms/" + formId + "/qr/download")
                .param("size", "400")
                .header("Authorization", "Bearer " + adminToken)).andReturn();
        assertThat(qrDownload.getResponse().getStatus()).isEqualTo(200);
        assertThat(qrDownload.getResponse().getContentType()).contains("image/png");
        assertThat(qrDownload.getResponse().getHeader("Content-Disposition"))
                .contains("attachment").contains("feedback-qr-" + formId + ".png");
        BufferedImage downloadedImage = ImageIO.read(new ByteArrayInputStream(qrDownload.getResponse().getContentAsByteArray()));
        assertThat(downloadedImage.getWidth()).isEqualTo(400);

        // ---- Public form ----
        ApiResult publicForm = doGet("/api/public/feedback/" + publicToken, null, 200);
        assertThat(publicForm.data().get("title").asText()).isEqualTo("Semester Feedback 2026");
        assertThat(publicForm.data().get("collegeName").asText()).isEqualTo("Flow College");
        assertThat(publicForm.data().get("allowAnonymous").asBoolean()).isTrue();
        assertThat(publicForm.data().get("successMessage").asText()).isEqualTo("Thank you for your feedback!");
        assertThat(publicForm.data().get("questions").size()).isEqualTo(3);
        assertThat(publicForm.data().get("questions").get(2).get("options").size()).isEqualTo(3);

        // ---- Invalid public submissions ----
        ApiResult missingRequired = submitFeedback(publicToken,
                Map.of("answers", List.of(ratingAnswer(ratingQId, 5))), 400);
        assertThat(missingRequired.body().get("message").asText()).contains("required");

        submitFeedback(publicToken, Map.of("answers", List.of(
                ratingAnswer(ratingQId, 7),
                answer(textQId, "Great teachers"))), 400);

        submitFeedback(publicToken, Map.of("answers", List.of(
                ratingAnswer(ratingQId, 3.5),
                answer(textQId, "Great teachers"))), 400);

        submitFeedback(publicToken, Map.of("answers", List.of(
                ratingAnswer(ratingQId, 5),
                answer(textQId, "ok"))), 400);

        submitFeedback(publicToken, Map.of("answers", List.of(
                ratingAnswer(ratingQId, 5),
                answer(textQId, "Great teachers"),
                optionAnswer(choiceQId, UUID.randomUUID()))), 400);

        submitFeedback(publicToken, Map.of(
                "website", "http://spam.example",
                "answers", List.of(ratingAnswer(ratingQId, 5), answer(textQId, "Spam message"))), 400);

        // Nothing was stored by the rejected submissions.
        ApiResult beforeSubmit = doGet("/api/admin/feedback-responses?formId=" + formId, adminToken, 200);
        assertThat(beforeSubmit.data().get("totalElements").asLong()).isZero();

        // ---- Valid public submissions ----
        ApiResult submit1 = submitFeedback(publicToken, Map.of("answers", List.of(
                ratingAnswer(ratingQId, 5),
                answer(textQId, "Great teachers and labs"),
                optionAnswer(choiceQId, libraryOptionId))), 201);
        assertThat(submit1.body().get("message").asText()).isEqualTo("Thank you for your feedback!");
        assertThat(submit1.data().get("responseId").asText()).isNotBlank();
        assertThat(submit1.data().get("submittedAt").asText()).isNotBlank();
        assertThat(submit1.body().toString()).doesNotContain("selectedOptionIds").doesNotContain("questionText");

        List<String> selectedIds = new ArrayList<>();
        selectedIds.add(labsOptionId.toString());
        ApiResult submit2 = submitFeedback(publicToken, Map.of(
                "respondentName", "Asha Verma",
                "respondentEmail", "Asha@Example.com",
                "answers", List.of(
                        ratingAnswer(ratingQId, 3),
                        answer(textQId, "Good library"),
                        optionAnswer(choiceQId, librariesSafe(selectedIds)))), 201);
        UUID response2Id = UUID.fromString(submit2.data().get("responseId").asText());

        // ---- Response management ----
        ApiResult responses = doGet("/api/admin/feedback-responses?formId=" + formId, adminToken, 200);
        assertThat(responses.data().get("totalElements").asLong()).isEqualTo(2);
        assertThat(responses.data().get("content").size()).isEqualTo(2);
        assertThat(responses.data().get("content").get(0).hasNonNull("answers")).isFalse();

        ApiResult search = doGet("/api/admin/feedback-responses?search=asha", adminToken, 200);
        assertThat(search.data().get("totalElements").asLong()).isEqualTo(1);
        assertThat(search.data().get("content").get(0).get("respondentName").asText()).isEqualTo("Asha Verma");

        ApiResult ratingFiltered = doGet("/api/admin/feedback-responses?minRating=4&maxRating=5", adminToken, 200);
        assertThat(ratingFiltered.data().get("totalElements").asLong()).isEqualTo(1);
        assertThat(ratingFiltered.data().get("content").get(0).get("averageRating").asDouble()).isEqualTo(5.0);

        String today = LocalDate.now().toString();
        ApiResult dateFiltered = doGet("/api/admin/feedback-responses?from=" + today + "&to=" + today, adminToken, 200);
        assertThat(dateFiltered.data().get("totalElements").asLong()).isEqualTo(2);

        ApiResult futureFiltered = doGet("/api/admin/feedback-responses?from=" + LocalDate.now().plusDays(1), adminToken, 200);
        assertThat(futureFiltered.data().get("totalElements").asLong()).isZero();

        doGet("/api/admin/feedback-responses?from=" + LocalDate.now().plusDays(1) + "&to=" + today, adminToken, 400);
        doGet("/api/admin/feedback-responses?minRating=9", adminToken, 400);
        doGet("/api/admin/feedback-responses?minRating=4&maxRating=2", adminToken, 400);

        ApiResult responseDetail = doGet("/api/admin/feedback-responses/" + response2Id, adminToken, 200);
        assertThat(responseDetail.data().get("formId").asText()).isEqualTo(formId.toString());
        assertThat(responseDetail.data().get("formTitle").asText()).isEqualTo("Semester Feedback 2026");
        assertThat(responseDetail.data().get("respondentName").asText()).isEqualTo("Asha Verma");
        assertThat(responseDetail.data().get("respondentEmail").asText()).isEqualTo("asha@example.com");
        assertThat(responseDetail.data().get("anonymous").asBoolean()).isFalse();
        assertThat(responseDetail.data().get("averageRating").asDouble()).isEqualTo(3.0);
        assertThat(responseDetail.data().get("answers").size()).isEqualTo(3);

        JsonNode ratingAnswer = responseDetail.data().get("answers").get(0);
        assertThat(ratingAnswer.get("questionType").asText()).isEqualTo("STAR_RATING");
        assertThat(ratingAnswer.get("numericValue").asDouble()).isEqualTo(3.0);
        assertThat(ratingAnswer.get("ratingValue").asDouble()).isEqualTo(3.0);
        assertThat(ratingAnswer.get("answerText").asText()).isEqualTo("3");

        JsonNode choiceAnswer = responseDetail.data().get("answers").get(2);
        assertThat(choiceAnswer.get("questionType").asText()).isEqualTo("MULTIPLE_CHOICE");
        assertThat(choiceAnswer.get("answerText").asText()).isEqualTo("Labs");
        assertThat(choiceAnswer.get("selectedOptionIds").get(0).asText()).isEqualTo(labsOptionId.toString());

        ApiResult byForm = doGet("/api/admin/feedback-forms/" + formId + "/responses", adminToken, 200);
        assertThat(byForm.data().get("totalElements").asLong()).isEqualTo(2);

        // ---- Analytics ----
        ApiResult dashboard = doGet("/api/admin/dashboard", adminToken, 200);
        assertThat(dashboard.data().get("totalForms").asLong()).isEqualTo(2);
        assertThat(dashboard.data().get("publishedForms").asLong()).isEqualTo(1);
        assertThat(dashboard.data().get("draftForms").asLong()).isEqualTo(1);
        assertThat(dashboard.data().get("totalResponses").asLong()).isEqualTo(2);
        assertThat(dashboard.data().get("responsesThisMonth").asLong()).isEqualTo(2);
        assertThat(dashboard.data().get("averageRating").asDouble()).isEqualTo(4.0);
        assertThat(dashboard.data().get("ratingDistribution").size()).isEqualTo(5);
        assertThat(dashboard.data().get("ratingDistribution").get(2).get("rating").asInt()).isEqualTo(3);
        assertThat(dashboard.data().get("ratingDistribution").get(2).get("count").asLong()).isEqualTo(1);
        assertThat(dashboard.data().get("ratingDistribution").get(4).get("rating").asInt()).isEqualTo(5);
        assertThat(dashboard.data().get("ratingDistribution").get(4).get("count").asLong()).isEqualTo(1);
        assertThat(dashboard.data().get("monthlyTrends").size()).isEqualTo(12);
        assertThat(dashboard.data().get("recentResponses").size()).isEqualTo(2);

        ApiResult analyticsDashboard = doGet("/api/admin/analytics/dashboard", adminToken, 200);
        assertThat(analyticsDashboard.data().get("totalResponses").asLong()).isEqualTo(2);
        assertThat(analyticsDashboard.data().get("averageRating").asDouble()).isEqualTo(4.0);

        ApiResult summary = doGet("/api/admin/analytics/feedback-summary?formId=" + formId, adminToken, 200);
        assertThat(summary.data().get("totalForms").asLong()).isEqualTo(1);
        assertThat(summary.data().get("publishedForms").asLong()).isEqualTo(1);
        assertThat(summary.data().get("totalResponses").asLong()).isEqualTo(2);
        assertThat(summary.data().get("averageRating").asDouble()).isEqualTo(4.0);
        assertThat(summary.data().get("anonymousResponses").asLong()).isEqualTo(1);
        assertThat(summary.data().get("identifiedResponses").asLong()).isEqualTo(1);
        assertThat(summary.data().get("ratingDistribution").size()).isEqualTo(5);
        assertThat(summary.data().get("monthlyTrends").size()).isEqualTo(12);

        ApiResult overallSummary = doGet("/api/admin/analytics/feedback-summary", adminToken, 200);
        assertThat(overallSummary.data().get("totalForms").asLong()).isEqualTo(2);
        assertThat(overallSummary.data().get("totalResponses").asLong()).isEqualTo(2);

        ApiResult performance = doGet("/api/admin/analytics/form-performance", adminToken, 200);
        assertThat(performance.data().size()).isEqualTo(2);
        assertThat(performance.data().get(0).get("formId").asText()).isEqualTo(formId.toString());
        assertThat(performance.data().get(0).get("responses").asLong()).isEqualTo(2);
        assertThat(performance.data().get(0).get("averageRating").asDouble()).isEqualTo(4.0);
        assertThat(performance.data().get(0).get("lastResponseAt").isNull()).isFalse();
        assertThat(performance.data().get(1).get("title").asText()).isEqualTo("Library Survey");
        assertThat(performance.data().get(1).get("responses").asLong()).isZero();

        // ---- PDF reports ----
        MvcResult formPdf = mockMvc.perform(MockMvcRequestBuilders.get("/api/admin/reports/feedback/" + formId + "/pdf")
                .header("Authorization", "Bearer " + adminToken)).andReturn();
        assertThat(formPdf.getResponse().getStatus()).isEqualTo(200);
        assertThat(formPdf.getResponse().getContentType()).isEqualTo("application/pdf");
        assertThat(formPdf.getResponse().getHeader("Content-Disposition"))
                .contains("attachment").contains("feedback-report-semester-feedback-2026-").contains(".pdf");
        byte[] formPdfBytes = formPdf.getResponse().getContentAsByteArray();
        assertThat(formPdfBytes.length).isGreaterThan(1000);
        assertThat(new String(formPdfBytes, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");

        MvcResult responsesPdf = mockMvc.perform(MockMvcRequestBuilders.get("/api/admin/reports/responses/pdf")
                .param("formId", formId.toString())
                .param("from", today)
                .param("to", today)
                .header("Authorization", "Bearer " + adminToken)).andReturn();
        assertThat(responsesPdf.getResponse().getStatus()).isEqualTo(200);
        assertThat(responsesPdf.getResponse().getContentType()).isEqualTo("application/pdf");
        assertThat(responsesPdf.getResponse().getHeader("Content-Disposition"))
                .contains("attachment").contains("feedback-responses-report-").contains(".pdf");
        byte[] responsesPdfBytes = responsesPdf.getResponse().getContentAsByteArray();
        assertThat(responsesPdfBytes.length).isGreaterThan(1000);
        assertThat(new String(responsesPdfBytes, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");

        MvcResult allResponsesPdf = mockMvc.perform(MockMvcRequestBuilders.get("/api/admin/reports/responses/pdf")
                .header("Authorization", "Bearer " + adminToken)).andReturn();
        assertThat(allResponsesPdf.getResponse().getStatus()).isEqualTo(200);

        // ---- Form lifecycle: unpublish, close, reopen, archive ----
        ApiResult unpublished = doPatch("/api/admin/feedback-forms/" + formId + "/publish",
                adminToken, Map.of("published", false), 200);
        assertThat(unpublished.data().get("status").asText()).isEqualTo("DRAFT");
        doGet("/api/public/feedback/" + publicToken, null, 404);

        // Publish again through the status endpoint.
        ApiResult republished = doPatch("/api/admin/feedback-forms/" + formId + "/status",
                adminToken, Map.of("status", "PUBLISHED"), 200);
        assertThat(republished.data().get("status").asText()).isEqualTo("PUBLISHED");
        doGet("/api/public/feedback/" + publicToken, null, 200);

        // Closed form is visible but no longer accepts responses.
        ApiResult closed = doPatch("/api/admin/feedback-forms/" + formId + "/status",
                adminToken, Map.of("status", "CLOSED"), 200);
        assertThat(closed.data().get("status").asText()).isEqualTo("CLOSED");
        assertThat(closed.data().get("closedAt").isNull()).isFalse();
        ApiResult closedGet = doGet("/api/public/feedback/" + publicToken, null, 400);
        assertThat(closedGet.body().get("message").asText()).contains("closed");
        submitFeedback(publicToken, Map.of("answers", List.of(
                ratingAnswer(ratingQId, 4), answer(textQId, "Trying after close"))), 400);

        // Reopen, then archive.
        doPatch("/api/admin/feedback-forms/" + formId + "/status", adminToken, Map.of("status", "PUBLISHED"), 200);
        doGet("/api/public/feedback/" + publicToken, null, 200);

        ApiResult archived = doPatch("/api/admin/feedback-forms/" + formId + "/status",
                adminToken, Map.of("status", "ARCHIVED"), 200);
        assertThat(archived.data().get("status").asText()).isEqualTo("ARCHIVED");
        ApiResult archivePublish = doPatch("/api/admin/feedback-forms/" + formId + "/publish",
                adminToken, Map.of("published", true), 400);
        assertThat(archivePublish.body().get("message").asText()).contains("Archived");
        doGet("/api/public/feedback/" + publicToken, null, 404);

        // ---- Soft delete ----
        doDelete("/api/admin/feedback-forms/" + formId, adminToken, 200);
        doGet("/api/admin/feedback-forms/" + formId, adminToken, 404);
        doGet("/api/public/feedback/" + publicToken, null, 404);
    }

    private static UUID[] librariesSafe(List<String> ids) {
        return ids.stream().map(UUID::fromString).toArray(UUID[]::new);
    }

    @Test
    void nonAnonymousFormRequiresRespondentIdentity() throws Exception {
        String superToken = loginSuperAdmin();
        UUID collegeId = uuid(createCollege(superToken, "ident-col", "Identity College", "ident@col.edu").data(), "id");
        String adminToken = createAndLoginCollegeAdmin(superToken, collegeId, "ident-admin@col.edu");

        ApiResult formCreated = doPost("/api/admin/feedback-forms", adminToken,
                Map.of("title", "Identified Feedback", "allowAnonymous", false), 201);
        UUID formId = uuid(formCreated.data(), "id");
        String publicToken = formCreated.data().get("publicToken").asText();
        assertThat(formCreated.data().get("allowAnonymous").asBoolean()).isFalse();

        UUID questionId = uuid(addQuestion(adminToken, formId, shortTextQuestion("Share your feedback", false)), "id");
        publishForm(adminToken, formId);

        ApiResult publicForm = doGet("/api/public/feedback/" + publicToken, null, 200);
        assertThat(publicForm.data().get("allowAnonymous").asBoolean()).isFalse();

        // Name and email are mandatory for identified forms.
        Map<String, Object> answersOnly = Map.of("answers", List.of(answer(questionId, "Good campus")));
        ApiResult withoutIdentity = submitFeedback(publicToken, answersOnly, 400);
        assertThat(withoutIdentity.body().get("message").asText())
                .contains("Respondent name is required")
                .contains("Respondent email is required");

        Map<String, Object> nameOnly = new LinkedHashMap<>(answersOnly);
        nameOnly.put("respondentName", "Rahul");
        ApiResult withoutEmail = submitFeedback(publicToken, nameOnly, 400);
        assertThat(withoutEmail.body().get("message").asText()).contains("Respondent email is required");

        Map<String, Object> full = new LinkedHashMap<>(nameOnly);
        full.put("respondentEmail", "Rahul@Example.com");
        ApiResult submitted = submitFeedback(publicToken, full, 201);
        UUID responseId = UUID.fromString(submitted.data().get("responseId").asText());

        ApiResult detail = doGet("/api/admin/feedback-responses/" + responseId, adminToken, 200);
        assertThat(detail.data().get("respondentName").asText()).isEqualTo("Rahul");
        assertThat(detail.data().get("respondentEmail").asText()).isEqualTo("rahul@example.com");
        assertThat(detail.data().get("anonymous").asBoolean()).isFalse();
        assertThat(detail.data().get("averageRating").isNull()).isTrue();
        assertThat(detail.data().get("answers").size()).isEqualTo(1);
        assertThat(detail.data().get("answers").get(0).get("answerText").asText()).isEqualTo("Good campus");
    }

    @Test
    void invalidPayloadsAndMalformedRequestsReturnSafeErrors() throws Exception {
        String superToken = loginSuperAdmin();
        UUID collegeId = uuid(createCollege(superToken, "valid-col", "Validation College", "valid@col.edu").data(), "id");
        String adminToken = createAndLoginCollegeAdmin(superToken, collegeId, "valid-admin@col.edu");

        ApiResult missingTitle = doPost("/api/admin/feedback-forms", adminToken, Map.of("title", "  "), 400);
        assertThat(missingTitle.body().get("message").asText()).isEqualTo("Form title is required");
        assertThat(missingTitle.body().get("data").get("title").asText()).isEqualTo("Form title is required");

        ApiResult tooLongTitle = doPost("/api/admin/feedback-forms", adminToken,
                Map.of("title", "x".repeat(200)), 400);
        assertThat(tooLongTitle.body().get("data").get("title").asText()).isNotBlank();

        UUID formId = uuid(createForm(adminToken, "Validation Form"), "id");
        doPatch("/api/admin/feedback-forms/" + formId + "/status", adminToken,
                Map.of("status", "NOT_A_STATUS"), 400);
        doPatch("/api/admin/feedback-forms/" + formId + "/status", adminToken, Map.of(), 400);
        doGet("/api/admin/feedback-forms/not-a-uuid", adminToken, 400);
        doPut("/api/admin/feedback-forms/" + UUID.randomUUID(), adminToken, Map.of("title", "Missing"), 404);
        doDelete("/api/admin/feedback-forms/" + UUID.randomUUID(), adminToken, 404);
        doGet("/api/admin/feedback-responses/" + UUID.randomUUID(), adminToken, 404);
        doGet("/api/admin/reports/feedback/" + UUID.randomUUID() + "/pdf", adminToken, 404);
    }
}
