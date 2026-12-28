package com.feedback.dto.request;

import jakarta.validation.constraints.Size;

public record ResetPasswordRequest(
        @Size(min = 8, max = 100, message = "Password must be between 8 and 100 characters")
        String newPassword
) {
}
