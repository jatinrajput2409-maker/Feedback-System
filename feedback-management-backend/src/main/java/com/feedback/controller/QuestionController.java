package com.feedback.controller;

import com.feedback.dto.request.QuestionRequest;
import com.feedback.dto.response.ApiResponse;
import com.feedback.dto.response.QuestionResponse;
import com.feedback.service.QuestionService;
import com.feedback.util.RequestUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
@Tag(name = "College Admin - Questions", description = "Dynamic question builder for feedback forms")
public class QuestionController {

    private final QuestionService questionService;

    @PostMapping("/feedback-forms/{formId}/questions")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add a question to a feedback form")
    public ApiResponse<QuestionResponse> add(@PathVariable UUID formId,
                                             @Valid @RequestBody QuestionRequest request,
                                             HttpServletRequest httpRequest) {
        return ApiResponse.ok("Question created successfully",
                questionService.add(formId, request, RequestUtils.getClientIp(httpRequest)));
    }

    @GetMapping("/feedback-forms/{formId}/questions")
    @Operation(summary = "List all questions of a feedback form in display order")
    public ApiResponse<List<QuestionResponse>> list(@PathVariable UUID formId) {
        return ApiResponse.ok("Questions fetched successfully", questionService.list(formId));
    }

    @PutMapping("/questions/{questionId}")
    @Operation(summary = "Update a question and its options")
    public ApiResponse<QuestionResponse> update(@PathVariable UUID questionId,
                                                @Valid @RequestBody QuestionRequest request,
                                                HttpServletRequest httpRequest) {
        return ApiResponse.ok("Question updated successfully",
                questionService.update(questionId, request, RequestUtils.getClientIp(httpRequest)));
    }

    @DeleteMapping("/questions/{questionId}")
    @Operation(summary = "Delete a question")
    public ApiResponse<Void> delete(@PathVariable UUID questionId, HttpServletRequest httpRequest) {
        questionService.delete(questionId, RequestUtils.getClientIp(httpRequest));
        return ApiResponse.ok("Question deleted successfully");
    }
}
