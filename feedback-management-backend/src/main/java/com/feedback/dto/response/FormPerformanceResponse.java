package com.feedback.dto.response;

import com.feedback.enums.FormStatus;

import java.time.LocalDateTime;
import java.util.UUID;

public record FormPerformanceResponse(
        UUID formId,
        String title,
        FormStatus status,
        long responses,
        Double averageRating,
        LocalDateTime lastResponseAt,
        LocalDateTime publishedAt
) {
}
