package com.feedback.dto.response;

import com.feedback.enums.QuestionType;

import java.util.List;
import java.util.UUID;

public record FeedbackAnswerDto(
        UUID questionId,
        String questionText,
        QuestionType questionType,
        String answerText,
        Double numericValue,
        Double ratingValue,
        List<UUID> selectedOptionIds
) {
}
