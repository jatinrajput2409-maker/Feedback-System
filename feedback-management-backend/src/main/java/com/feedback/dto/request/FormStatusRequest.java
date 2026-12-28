package com.feedback.dto.request;

import com.feedback.enums.FormStatus;
import jakarta.validation.constraints.NotNull;

public record FormStatusRequest(
        @NotNull(message = "Status is required")
        FormStatus status
) {
}
