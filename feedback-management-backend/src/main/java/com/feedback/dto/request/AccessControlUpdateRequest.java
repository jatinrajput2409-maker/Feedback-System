package com.feedback.dto.request;

import jakarta.validation.constraints.NotNull;

import java.util.List;

public record AccessControlUpdateRequest(
        @NotNull(message = "Module list is required.")
        List<String> modules
) {
}
