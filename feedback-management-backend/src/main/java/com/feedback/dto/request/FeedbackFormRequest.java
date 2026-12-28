package com.feedback.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record FeedbackFormRequest(
        @NotBlank(message = "Form title is required")
        @Size(max = 150, message = "Form title must be at most 150 characters")
        String title,

        @Size(max = 4000, message = "Description must be at most 4000 characters")
        String description,

        Boolean allowAnonymous,

        @Size(max = 500, message = "Success message must be at most 500 characters")
        String successMessage
) {
}
