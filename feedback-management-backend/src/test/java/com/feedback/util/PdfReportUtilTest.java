package com.feedback.util;

import com.feedback.dto.response.FeedbackAnswerDto;
import com.feedback.dto.response.FeedbackResponseDto;
import com.feedback.enums.QuestionType;
import com.lowagie.text.pdf.PdfReader;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class PdfReportUtilTest {

    private final PdfReportUtil pdfReportUtil = new PdfReportUtil();

    @Test
    void generatesValidPdfWithAllResponseDetails() throws Exception {
        UUID questionId = UUID.randomUUID();
        FeedbackAnswerDto rating = new FeedbackAnswerDto(questionId, "How would you rate us?",
                QuestionType.STAR_RATING, "4", 4.0, 4.0, List.of());
        FeedbackAnswerDto comment = new FeedbackAnswerDto(UUID.randomUUID(), "Any suggestions?",
                QuestionType.SHORT_TEXT, "More lab hours please", null, null, List.of());
        FeedbackResponseDto response = new FeedbackResponseDto(
                UUID.randomUUID(),
                UUID.randomUUID(),
                "Semester Feedback",
                UUID.randomUUID(),
                "Asha Verma",
                "asha@example.com",
                false,
                4.0,
                LocalDateTime.now(),
                List.of(rating, comment));

        Map<Integer, Long> distribution = new LinkedHashMap<>();
        for (int i = 1; i <= 5; i++) {
            distribution.put(i, i == 4 ? 1L : 0L);
        }
        PdfReportUtil.ReportModel model = new PdfReportUtil.ReportModel(
                "Test Institute of Technology",
                null,
                "Feedback Report",
                "Semester Feedback",
                LocalDateTime.now(),
                List.of(response),
                distribution);

        byte[] pdf = pdfReportUtil.generate(model);

        assertThat(pdf.length).isGreaterThan(1000);
        assertThat(new String(pdf, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
        try (PdfReader reader = new PdfReader(pdf)) {
            assertThat(reader.getNumberOfPages()).isGreaterThanOrEqualTo(1);
        }
    }

    @Test
    void generatesReportWhenThereAreNoResponses() throws Exception {
        Map<Integer, Long> distribution = new LinkedHashMap<>();
        for (int i = 1; i <= 5; i++) {
            distribution.put(i, 0L);
        }
        PdfReportUtil.ReportModel model = new PdfReportUtil.ReportModel(
                "Empty College",
                null,
                "Feedback Responses Report",
                "All Feedback Forms",
                LocalDateTime.now(),
                List.of(),
                distribution);

        byte[] pdf = pdfReportUtil.generate(model);

        assertThat(new String(pdf, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
        try (PdfReader reader = new PdfReader(pdf)) {
            assertThat(reader.getNumberOfPages()).isEqualTo(1);
        }
    }
}
