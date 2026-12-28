package com.feedback.dto.request;

import com.feedback.enums.UserStatus;
import jakarta.validation.constraints.NotNull;

public record AdminStatusRequest(
        @NotNull(message = "Status is required")
        UserStatus status
) {
}
