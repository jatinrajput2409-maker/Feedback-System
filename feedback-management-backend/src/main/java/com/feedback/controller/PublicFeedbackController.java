package com.feedback.controller;

import com.feedback.dto.request.FeedbackSubmissionRequest;
import com.feedback.dto.response.ApiResponse;
import com.feedback.dto.response.PublicFormResponse;
import com.feedback.dto.response.SubmissionResponse;
import com.feedback.service.PublicFeedbackService;
import com.feedback.util.RequestUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/public/feedback")
@RequiredArgsConstructor
@SecurityRequirements
@Tag(name = "Public Feedback", description = "Anonymous public endpoints for published feedback forms. No login required.")
public class PublicFeedbackController {

    private final PublicFeedbackService publicFeedbackService;

    @GetMapping("/{publicToken}")
    @Operation(summary = "Open a published feedback form by its public token")
    public ApiResponse<PublicFormResponse> getForm(@PathVariable String publicToken, HttpServletRequest httpRequest) {
        return ApiResponse.ok("Feedback form fetched successfully",
                publicFeedbackService.getPublishedForm(publicToken, RequestUtils.getClientIp(httpRequest)));
    }

    @PostMapping("/{publicToken}/submit")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Submit feedback answers for a published feedback form")
    public ApiResponse<SubmissionResponse> submit(@PathVariable String publicToken,
                                                  @Valid @RequestBody FeedbackSubmissionRequest request,
                                                  HttpServletRequest httpRequest) {
        String userAgent = RequestUtils.truncate(httpRequest.getHeader("User-Agent"), 500);
        SubmissionResponse response = publicFeedbackService.submit(
                publicToken, request, RequestUtils.getClientIp(httpRequest), userAgent);
        return ApiResponse.ok(response.message(), response);
    }
}
