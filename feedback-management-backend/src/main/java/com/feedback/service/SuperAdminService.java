package com.feedback.service;

import com.feedback.dto.request.AccessControlUpdateRequest;
import com.feedback.dto.response.ActivityLogResponse;
import com.feedback.dto.response.CollegeAccessResponse;
import com.feedback.dto.response.PagedResponse;
import com.feedback.dto.response.SuperAdminDashboardResponse;

import java.util.List;
import java.util.UUID;

public interface SuperAdminService {

    SuperAdminDashboardResponse dashboard();

    PagedResponse<ActivityLogResponse> activityLogs(String action, UUID collegeId, UUID userId, int page, int size);

    List<CollegeAccessResponse> accessControlList();

    CollegeAccessResponse updateAccessControl(UUID collegeId, AccessControlUpdateRequest request, String ipAddress);
}
