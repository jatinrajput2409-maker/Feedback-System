package com.feedback.dto.request;

import com.feedback.enums.CollegeStatus;
import jakarta.validation.constraints.NotNull;

public record CollegeStatusRequest(
        @NotNull(message = "Status is required")
        CollegeStatus status
) {
}
