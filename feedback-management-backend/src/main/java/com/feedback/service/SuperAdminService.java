package com.feedback.service;

import com.feedback.dto.response.ActivityLogResponse;
import com.feedback.dto.response.PagedResponse;
import com.feedback.dto.response.SuperAdminDashboardResponse;

import java.util.UUID;

public interface SuperAdminService {

    SuperAdminDashboardResponse dashboard();

    PagedResponse<ActivityLogResponse> activityLogs(String action, UUID collegeId, UUID userId, int page, int size);
}
