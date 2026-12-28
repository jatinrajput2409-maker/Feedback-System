package com.feedback.dto.request;

import com.feedback.enums.QuestionType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record QuestionRequest(
        @NotBlank(message = "Question text is required")
        @Size(max = 2000, message = "Question text must be at most 2000 characters")
        String questionText,

        @Size(max = 500, message = "Help text must be at most 500 characters")
        String helpText,

        @NotNull(message = "Question type is required")
        QuestionType questionType,

        Boolean required,

        @Min(value = 0, message = "Display order must be zero or greater")
        Integer displayOrder,

        @Valid
        List<QuestionOptionRequest> options,

        @Min(value = 0, message = "Minimum length must be zero or greater")
        Integer minLength,

        @Min(value = 1, message = "Maximum length must be at least 1")
        Integer maxLength,

        Integer minValue,

        Integer maxValue,

        @Min(value = 0, message = "Minimum selections must be zero or greater")
        Integer minSelections,

        @Min(value = 1, message = "Maximum selections must be at least 1")
        Integer maxSelections,

        @Size(max = 500, message = "Validation pattern must be at most 500 characters")
        String validationPattern
) {
}
