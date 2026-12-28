package com.feedback.dto.response;

import com.feedback.enums.QuestionType;

import java.util.List;
import java.util.UUID;

public record QuestionResponse(
        UUID id,
        UUID formId,
        String questionText,
        String helpText,
        QuestionType questionType,
        boolean required,
        int displayOrder,
        Integer minLength,
        Integer maxLength,
        Integer minValue,
        Integer maxValue,
        Integer minSelections,
        Integer maxSelections,
        String validationPattern,
        List<QuestionOptionResponse> options
) {
}
