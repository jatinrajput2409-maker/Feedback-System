package com.feedback.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.feedback.enums.FormStatus;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record FeedbackFormResponse(
        UUID id,
        UUID collegeId,
        String collegeName,
        String title,
        String description,
        FormStatus status,
        String publicToken,
        String publicUrl,
        boolean allowAnonymous,
        String successMessage,
        int questionCount,
        long responseCount,
        LocalDateTime publishedAt,
        LocalDateTime closedAt,
        UUID createdBy,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        @JsonInclude(JsonInclude.Include.NON_NULL) List<QuestionResponse> questions
) {
}
