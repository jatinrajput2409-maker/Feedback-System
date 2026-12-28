package com.feedback.controller;

import com.feedback.dto.response.ApiResponse;
import com.feedback.dto.response.FeedbackResponseDto;
import com.feedback.dto.response.PagedResponse;
import com.feedback.service.FeedbackResponseService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
@Tag(name = "College Admin - Feedback Responses", description = "View, search and filter submitted feedback for the admin's college")
public class FeedbackResponseController {

    private final FeedbackResponseService feedbackResponseService;

    @GetMapping("/feedback-responses")
    @Operation(summary = "List feedback responses of the logged-in admin's college with filters and pagination")
    public ApiResponse<PagedResponse<FeedbackResponseDto>> list(
            @RequestParam(required = false) UUID formId,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Double minRating,
            @RequestParam(required = false) Double maxRating,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok("Feedback responses fetched successfully",
                feedbackResponseService.list(formId, search, from, to, minRating, maxRating, page, size));
    }

    @GetMapping("/feedback-responses/{responseId}")
    @Operation(summary = "Get one feedback response with question-wise answers")
    public ApiResponse<FeedbackResponseDto> get(@PathVariable UUID responseId) {
        return ApiResponse.ok("Feedback response fetched successfully", feedbackResponseService.get(responseId));
    }

    @GetMapping("/feedback-forms/{formId}/responses")
    @Operation(summary = "List feedback responses for one form of the logged-in admin's college")
    public ApiResponse<PagedResponse<FeedbackResponseDto>> listByForm(
            @PathVariable UUID formId,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Double minRating,
            @RequestParam(required = false) Double maxRating,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok("Feedback responses fetched successfully",
                feedbackResponseService.listByForm(formId, search, from, to, minRating, maxRating, page, size));
    }
}
