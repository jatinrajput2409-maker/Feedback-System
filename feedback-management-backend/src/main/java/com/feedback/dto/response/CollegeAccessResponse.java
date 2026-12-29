package com.feedback.dto.response;

import com.feedback.enums.CollegeStatus;

import java.util.List;
import java.util.UUID;

public record CollegeAccessResponse(
        UUID id,
        String name,
        String code,
        CollegeStatus status,
        List<String> enabledModules
) {
}
