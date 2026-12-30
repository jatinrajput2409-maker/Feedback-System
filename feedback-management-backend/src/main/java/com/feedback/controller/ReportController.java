package com.feedback.controller;

import com.feedback.dto.response.ApiResponse;
import com.feedback.dto.response.FeedbackResponseDto;
import com.feedback.service.GeneratedReport;
import com.feedback.service.ReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin/reports")
@RequiredArgsConstructor
@Tag(name = "College Admin - PDF Reports", description = "Download feedback PDF reports")
public class ReportController {

    private final ReportService reportService;

    @GetMapping("/feedback/{formId}/pdf")
    @Operation(summary = "Download the PDF report for one feedback form")
    public ResponseEntity<byte[]> formReport(@PathVariable UUID formId) {
        return pdfResponse(reportService.generateFormReport(formId));
    }

    @GetMapping("/responses/pdf")
    @Operation(summary = "Download a PDF report of feedback responses, optionally filtered by form, date range, text and rating")
    public ResponseEntity<byte[]> responsesReport(
            @RequestParam(required = false) UUID formId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Double minRating,
            @RequestParam(required = false) Double maxRating) {
        return pdfResponse(reportService.generateResponsesReport(formId, from, to, search, minRating, maxRating));
    }

    @GetMapping("/feedback/{formId}/preview")
    @Operation(summary = "Preview the rows of the PDF report for one feedback form")
    public ApiResponse<List<FeedbackResponseDto>> formPreview(@PathVariable UUID formId) {
        return ApiResponse.ok("Report preview fetched successfully", reportService.previewFormReport(formId));
    }

    @GetMapping("/responses/preview")
    @Operation(summary = "Preview the rows of the responses PDF report, optionally filtered by form, date range, text and rating")
    public ApiResponse<List<FeedbackResponseDto>> responsesPreview(
            @RequestParam(required = false) UUID formId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Double minRating,
            @RequestParam(required = false) Double maxRating) {
        return ApiResponse.ok("Report preview fetched successfully",
                reportService.previewResponsesReport(formId, from, to, search, minRating, maxRating));
    }

    private ResponseEntity<byte[]> pdfResponse(GeneratedReport report) {
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(report.fileName())
                .build();
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .contentLength(report.content().length)
                .body(report.content());
    }
}
