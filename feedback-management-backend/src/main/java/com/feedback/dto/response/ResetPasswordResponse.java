package com.feedback.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.UUID;

public record ResetPasswordResponse(
        UUID id,
        String email,
        @JsonInclude(JsonInclude.Include.NON_NULL) String temporaryPassword,
        String message
) {
}
