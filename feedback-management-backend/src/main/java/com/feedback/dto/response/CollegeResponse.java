package com.feedback.dto.response;

import com.feedback.enums.CollegeStatus;

import java.time.LocalDateTime;
import java.util.UUID;

public record CollegeResponse(
        UUID id,
        String name,
        String code,
        String email,
        String phone,
        String address,
        String city,
        String state,
        String country,
        String website,
        String logoUrl,
        CollegeStatus status,
        long adminCount,
        long formCount,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
