package com.feedback.dto.response;

import java.time.LocalDateTime;
import java.util.UUID;

public record ActivityLogResponse(
        UUID id,
        UUID userId,
        UUID collegeId,
        String action,
        String entityType,
        UUID entityId,
        String description,
        String ipAddress,
        LocalDateTime createdAt
) {
}
