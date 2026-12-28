package com.feedback.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

public record AnswerRequest(
        @NotNull(message = "Question id is required")
        UUID questionId,

        @Size(max = 10000, message = "Answer text must be at most 10000 characters")
        String answerText,

        Double numericValue,

        List<UUID> selectedOptionIds
) {
}
