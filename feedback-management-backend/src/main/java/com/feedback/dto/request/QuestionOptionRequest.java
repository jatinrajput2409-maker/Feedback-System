package com.feedback.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record QuestionOptionRequest(
        @NotBlank(message = "Option text is required")
        @Size(max = 255, message = "Option text must be at most 255 characters")
        String optionText
) {
}
