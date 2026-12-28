package com.feedback.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record FeedbackResponseDto(
        UUID id,
        UUID formId,
        String formTitle,
        UUID collegeId,
        String respondentName,
        String respondentEmail,
        boolean anonymous,
        Double averageRating,
        LocalDateTime submittedAt,
        @JsonInclude(JsonInclude.Include.NON_NULL) List<FeedbackAnswerDto> answers
) {
}
