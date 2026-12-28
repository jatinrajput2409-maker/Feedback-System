package com.feedback.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

public record FeedbackSubmissionRequest(
        @Size(max = 150, message = "Name must be at most 150 characters")
        String respondentName,

        @Email(message = "Respondent email must be valid")
        @Size(max = 150, message = "Email must be at most 150 characters")
        String respondentEmail,

        @NotEmpty(message = "At least one answer is required")
        @Valid
        List<AnswerRequest> answers,

        /**
         * Honeypot field. Real users never fill it. Non-empty values are treated as spam.
         */
        @Size(max = 255, message = "Invalid value")
        String website
) {
}
