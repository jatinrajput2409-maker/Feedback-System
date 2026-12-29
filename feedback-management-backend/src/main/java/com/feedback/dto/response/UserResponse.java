package com.feedback.dto.response;

import com.feedback.enums.CollegeStatus;
import com.feedback.enums.RoleName;
import com.feedback.enums.UserStatus;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record UserResponse(
        UUID id,
        String fullName,
        String email,
        String phone,
        RoleName role,
        UserStatus status,
        UUID collegeId,
        String collegeName,
        String collegeCode,
        CollegeStatus collegeStatus,
        LocalDateTime lastLoginAt,
        LocalDateTime createdAt,
        List<String> enabledModules
) {
}
