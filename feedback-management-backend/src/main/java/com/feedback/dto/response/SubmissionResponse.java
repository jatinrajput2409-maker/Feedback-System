package com.feedback.dto.response;

import java.time.LocalDateTime;
import java.util.UUID;

public record SubmissionResponse(
        UUID responseId,
        String message,
        LocalDateTime submittedAt
) {
}
