package com.feedback.util;

import com.feedback.dto.response.FeedbackAnswerDto;
import com.feedback.dto.response.FeedbackResponseDto;
import com.feedback.exception.ReportGenerationException;
import com.lowagie.text.Chunk;
import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.Image;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.ColumnText;
import com.lowagie.text.pdf.PdfContentByte;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfPageEventHelper;
import com.lowagie.text.pdf.PdfTemplate;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.stereotype.Component;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URLConnection;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/**
 * Builds formatted feedback PDF reports with OpenPDF.
 * Includes college name/logo, report metadata, summary statistics, rating distribution,
 * individual responses with question-wise answers and page numbering ("Page X of Y").
 */
@Component
public class PdfReportUtil {

    private static final DateTimeFormatter DATE_TIME_FORMAT = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm");
    private static final Color PRIMARY = new Color(37, 99, 235);
    private static final Color DARK = new Color(31, 41, 55);
    private static final Color MUTED = new Color(107, 114, 128);
    private static final Color LIGHT = new Color(243, 244, 246);
    private static final Color BORDER = new Color(209, 213, 219);
    private static final Color WHITE = new Color(255, 255, 255);

    public record ReportModel(
            String collegeName,
            String logoUrl,
            String reportTitle,
            String formTitle,
            LocalDateTime generatedAt,
            List<FeedbackResponseDto> responses,
            Map<Integer, Long> ratingDistribution
    ) {
    }

    public byte[] generate(ReportModel model) {
        try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            Document document = new Document(PageSize.A4, 36, 36, 48, 64);
            PdfWriter writer = PdfWriter.getInstance(document, output);
            writer.setPageEvent(new PageNumberEvent(model.reportTitle()));
            document.open();

            addHeader(document, model);
            addSummary(document, model);
            addResponses(document, model);

            document.close();
            return output.toByteArray();
        } catch (Exception ex) {
            throw new ReportGenerationException("Failed to generate PDF report", ex);
        }
    }

    private void addHeader(Document document, ReportModel model) throws Exception {
        PdfPTable header = new PdfPTable(new float[]{1f, 4f});
        header.setWidthPercentage(100);

        PdfPCell logoCell = new PdfPCell();
        logoCell.setBorder(Rectangle.NO_BORDER);
        logoCell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        logoCell.setPaddingRight(8);
        Image logo = loadLogo(model.logoUrl());
        if (logo != null) {
            logo.scaleToFit(64, 64);
            logoCell.addElement(logo);
        } else {
            logoCell.addElement(new Paragraph(" ", font(8, Font.NORMAL, MUTED)));
        }
        header.addCell(logoCell);

        PdfPCell titleCell = new PdfPCell();
        titleCell.setBorder(Rectangle.NO_BORDER);
        titleCell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        titleCell.addElement(new Paragraph(safe(model.collegeName()), font(18, Font.BOLD, PRIMARY)));
        titleCell.addElement(new Paragraph(safe(model.reportTitle()), font(13, Font.BOLD, DARK)));
        if (model.formTitle() != null && !model.formTitle().isBlank()) {
            titleCell.addElement(new Paragraph("Form: " + safe(model.formTitle()), font(10, Font.NORMAL, MUTED)));
        }
        LocalDateTime generatedAt = model.generatedAt() != null ? model.generatedAt() : LocalDateTime.now();
        titleCell.addElement(new Paragraph("Generated on: " + generatedAt.format(DATE_TIME_FORMAT), font(9, Font.NORMAL, MUTED)));
        header.addCell(titleCell);
        document.add(header);

        PdfPTable bar = new PdfPTable(1);
        bar.setWidthPercentage(100);
        bar.setSpacingBefore(8);
        bar.setSpacingAfter(14);
        PdfPCell barCell = new PdfPCell(new Phrase(" "));
        barCell.setFixedHeight(3f);
        barCell.setBorder(Rectangle.NO_BORDER);
        barCell.setBackgroundColor(PRIMARY);
        bar.addCell(barCell);
        document.add(bar);
    }

    private void addSummary(Document document, ReportModel model) throws Exception {
        List<FeedbackResponseDto> responses = model.responses() == null ? List.of() : model.responses();
        double average = responses.stream()
                .map(FeedbackResponseDto::averageRating)
                .filter(value -> value != null)
                .mapToDouble(Double::doubleValue)
                .average()
                .orElse(0.0);
        average = Math.round(average * 100.0) / 100.0;
        long ratedResponses = responses.stream().filter(response -> response.averageRating() != null).count();

        PdfPTable stats = new PdfPTable(3);
        stats.setWidthPercentage(100);
        stats.setWidths(new float[]{1f, 1f, 1f});
        stats.setSpacingAfter(12);
        stats.addCell(statCell("Total Responses", String.valueOf(responses.size())));
        stats.addCell(statCell("Average Rating", ratedResponses == 0 ? "N/A" : String.format("%.2f / 5", average)));
        stats.addCell(statCell("Rated Responses", String.valueOf(ratedResponses)));
        document.add(stats);

        document.add(sectionTitle("Rating Distribution"));
        PdfPTable distribution = new PdfPTable(new float[]{1.6f, 1.2f, 1.2f});
        distribution.setWidthPercentage(100);
        distribution.setSpacingAfter(14);
        addTableHeader(distribution, "Rating", "Responses", "Share");

        Map<Integer, Long> distributionMap = model.ratingDistribution();
        long totalRatings = distributionMap == null
                ? 0
                : distributionMap.values().stream().mapToLong(Long::longValue).sum();
        for (int rating = 5; rating >= 1; rating--) {
            long count = distributionMap == null ? 0 : distributionMap.getOrDefault(rating, 0L);
            double share = totalRatings == 0 ? 0.0 : (count * 100.0 / totalRatings);
            distribution.addCell(bodyCell(rating + " star" + (rating == 1 ? "" : "s")));
            distribution.addCell(bodyCell(String.valueOf(count)));
            distribution.addCell(bodyCell(String.format("%.1f%%", share)));
        }
        document.add(distribution);

        if (responses.isEmpty()) {
            Paragraph empty = new Paragraph("No responses have been submitted yet.", font(10, Font.ITALIC, MUTED));
            empty.setSpacingBefore(8);
            document.add(empty);
        }
    }

    private void addResponses(Document document, ReportModel model) throws Exception {
        List<FeedbackResponseDto> responses = model.responses() == null ? List.of() : model.responses();
        if (responses.isEmpty()) {
            return;
        }
        document.add(sectionTitle("Individual Feedback Details"));

        int index = 1;
        for (FeedbackResponseDto response : responses) {
            PdfPTable card = new PdfPTable(1);
            card.setWidthPercentage(100);
            card.setSpacingBefore(index == 1 ? 2 : 8);
            card.setKeepTogether(true);

            String dateText = response.submittedAt() != null
                    ? response.submittedAt().format(DATE_TIME_FORMAT)
                    : "N/A";
            PdfPCell headerCell = new PdfPCell(new Phrase(
                    "Response #" + index + "   |   " + dateText, font(10, Font.BOLD, WHITE)));
            headerCell.setBackgroundColor(PRIMARY);
            headerCell.setBorderColor(PRIMARY);
            headerCell.setPadding(7);
            card.addCell(headerCell);

            String respondent = response.anonymous()
                    ? "Anonymous"
                    : safe(response.respondentName()) + (response.respondentEmail() != null ? " (" + response.respondentEmail() + ")" : "");
            String ratingText = response.averageRating() != null
                    ? String.format("%.2f / 5", response.averageRating())
                    : "Not rated";
            PdfPCell metaCell = new PdfPCell(new Phrase(
                    "Respondent: " + respondent + "   |   Form: " + safe(response.formTitle()) + "   |   Average rating: " + ratingText,
                    font(9, Font.NORMAL, DARK)));
            metaCell.setBackgroundColor(LIGHT);
            metaCell.setBorderColor(BORDER);
            metaCell.setPadding(7);
            card.addCell(metaCell);
            document.add(card);

            List<FeedbackAnswerDto> answers = response.answers();
            if (answers == null || answers.isEmpty()) {
                Paragraph noAnswers = new Paragraph("No answers stored for this response.", font(9, Font.ITALIC, MUTED));
                noAnswers.setSpacingBefore(4);
                noAnswers.setSpacingAfter(8);
                document.add(noAnswers);
            } else {
                PdfPTable answersTable = new PdfPTable(new float[]{2.2f, 3.8f});
                answersTable.setWidthPercentage(100);
                answersTable.setSpacingBefore(4);
                answersTable.setSpacingAfter(10);
                addTableHeader(answersTable, "Question", "Answer");
                for (FeedbackAnswerDto answer : answers) {
                    answersTable.addCell(bodyCell(safe(answer.questionText())));
                    answersTable.addCell(bodyCell(formatAnswer(answer)));
                }
                document.add(answersTable);
            }
            index++;
        }
    }

    private String formatAnswer(FeedbackAnswerDto answer) {
        String text;
        if (answer.answerText() != null && !answer.answerText().isBlank()) {
            text = answer.answerText();
        } else if (answer.ratingValue() != null) {
            text = String.format("%.2f", answer.ratingValue());
        } else {
            text = "-";
        }
        if (answer.questionType() != null
                && answer.questionType().isRating()
                && answer.ratingValue() != null
                && !text.contains("rating:")) {
            text = text + "   (rating: " + String.format("%.2f", answer.ratingValue()) + " / 5)";
        }
        return safe(text);
    }

    private PdfPCell statCell(String label, String value) {
        Phrase phrase = new Phrase();
        phrase.add(new Chunk(label.toUpperCase() + "\n", font(8, Font.BOLD, MUTED)));
        phrase.add(new Chunk(value, font(16, Font.BOLD, DARK)));
        PdfPCell cell = new PdfPCell(phrase);
        cell.setBackgroundColor(LIGHT);
        cell.setBorderColor(BORDER);
        cell.setPadding(10);
        return cell;
    }

    private Paragraph sectionTitle(String text) {
        Paragraph paragraph = new Paragraph(text, font(12, Font.BOLD, PRIMARY));
        paragraph.setSpacingBefore(8);
        paragraph.setSpacingAfter(6);
        return paragraph;
    }

    private void addTableHeader(PdfPTable table, String... headers) {
        for (String header : headers) {
            PdfPCell cell = new PdfPCell(new Phrase(header, font(9, Font.BOLD, WHITE)));
            cell.setBackgroundColor(PRIMARY);
            cell.setBorderColor(PRIMARY);
            cell.setPadding(6);
            table.addCell(cell);
        }
    }

    private PdfPCell bodyCell(String text) {
        PdfPCell cell = new PdfPCell(new Paragraph(text, font(9, Font.NORMAL, DARK)));
        cell.setBorderColor(BORDER);
        cell.setPadding(6);
        cell.setVerticalAlignment(Element.ALIGN_TOP);
        return cell;
    }

    private Font font(float size, int style, Color color) {
        return new Font(Font.HELVETICA, size, style, color);
    }

    private Image loadLogo(String logoUrl) {
        if (logoUrl == null || logoUrl.isBlank()) {
            return null;
        }
        String trimmed = logoUrl.trim();
        if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
            return null;
        }
        try {
            URLConnection connection = URI.create(trimmed).toURL().openConnection();
            connection.setConnectTimeout(3000);
            connection.setReadTimeout(3000);
            if (connection instanceof HttpURLConnection http) {
                http.setInstanceFollowRedirects(true);
            }
            try (InputStream input = connection.getInputStream()) {
                byte[] bytes = input.readAllBytes();
                if (bytes.length == 0 || bytes.length > 2_000_000) {
                    return null;
                }
                Image image = Image.getInstance(bytes);
                image.scaleToFit(64, 64);
                return image;
            }
        } catch (Exception ex) {
            return null;
        }
    }

    private static String safe(String value) {
        if (value == null) {
            return "";
        }
        String cleaned = value.replace("\r\n", "\n").replace('\r', '\n');
        StringBuilder builder = new StringBuilder(cleaned.length());
        for (int i = 0; i < cleaned.length(); i++) {
            char c = cleaned.charAt(i);
            if (c == '\n' || c == '\t' || (c >= 32 && c != 127)) {
                builder.append(c);
            }
        }
        return builder.toString().trim();
    }

    /**
     * Draws the footer and the "Page X of Y" text on every page.
     */
    private static class PageNumberEvent extends PdfPageEventHelper {

        private final String reportTitle;
        private PdfTemplate totalPagesTemplate;
        private BaseFont baseFont;

        PageNumberEvent(String reportTitle) {
            this.reportTitle = reportTitle;
        }

        @Override
        public void onOpenDocument(PdfWriter writer, Document document) {
            totalPagesTemplate = writer.getDirectContent().createTemplate(30, 16);
            try {
                baseFont = BaseFont.createFont(BaseFont.HELVETICA, BaseFont.WINANSI, BaseFont.NOT_EMBEDDED);
            } catch (Exception ex) {
                baseFont = null;
            }
        }

        @Override
        public void onEndPage(PdfWriter writer, Document document) {
            if (baseFont == null) {
                return;
            }
            Font footerFont = new Font(baseFont, 8, Font.NORMAL, MUTED);
            PdfContentByte canvas = writer.getDirectContent();
            float lineY = document.bottom() - 20;
            canvas.setColorStroke(BORDER);
            canvas.setLineWidth(0.5f);
            canvas.moveTo(document.left(), lineY);
            canvas.lineTo(document.right(), lineY);
            canvas.stroke();

            float textY = lineY - 12;
            ColumnText.showTextAligned(canvas, Element.ALIGN_LEFT,
                    new Phrase(safe(reportTitle) + "  |  Confidential feedback report", footerFont),
                    document.left(), textY, 0);
            ColumnText.showTextAligned(canvas, Element.ALIGN_RIGHT,
                    new Phrase("Page " + writer.getPageNumber() + " of", footerFont),
                    document.right() - 24, textY, 0);
            canvas.addTemplate(totalPagesTemplate, document.right() - 20, textY);
        }

        @Override
        public void onCloseDocument(PdfWriter writer, Document document) {
            if (baseFont == null) {
                return;
            }
            totalPagesTemplate.beginText();
            totalPagesTemplate.setFontAndSize(baseFont, 8);
            totalPagesTemplate.setColorFill(MUTED);
            totalPagesTemplate.setTextMatrix(0, 0);
            totalPagesTemplate.showText(String.valueOf(writer.getPageNumber() - 1));
            totalPagesTemplate.endText();
        }
    }
}
