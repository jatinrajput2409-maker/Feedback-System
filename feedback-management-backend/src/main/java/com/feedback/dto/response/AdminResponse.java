package com.feedback.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.feedback.enums.RoleName;
import com.feedback.enums.UserStatus;

import java.time.LocalDateTime;
import java.util.UUID;

public record AdminResponse(
        UUID id,
        String fullName,
        String email,
        String phone,
        RoleName role,
        UserStatus status,
        UUID collegeId,
        String collegeName,
        String collegeCode,
        LocalDateTime lastLoginAt,
        LocalDateTime createdAt,
        @JsonInclude(JsonInclude.Include.NON_NULL) String temporaryPassword
) {
}
