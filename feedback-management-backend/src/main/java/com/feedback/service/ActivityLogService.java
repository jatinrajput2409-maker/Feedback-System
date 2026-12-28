package com.feedback.service;

import com.feedback.dto.response.ActivityLogResponse;
import com.feedback.dto.response.PagedResponse;

import java.util.UUID;

public interface ActivityLogService {

    void log(UUID userId,
             UUID collegeId,
             String action,
             String entityType,
             UUID entityId,
             String description,
             String ipAddress);

    PagedResponse<ActivityLogResponse> list(String action, UUID collegeId, UUID userId, int page, int size);
}
