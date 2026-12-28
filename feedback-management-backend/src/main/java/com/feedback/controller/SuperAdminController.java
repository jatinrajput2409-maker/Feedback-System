package com.feedback.controller;

import com.feedback.dto.response.ActivityLogResponse;
import com.feedback.dto.response.ApiResponse;
import com.feedback.dto.response.PagedResponse;
import com.feedback.dto.response.SuperAdminDashboardResponse;
import com.feedback.service.SuperAdminService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/superadmin")
@RequiredArgsConstructor
@Tag(name = "Super Admin - Dashboard & Logs", description = "Platform dashboard statistics and activity logs")
public class SuperAdminController {

    private final SuperAdminService superAdminService;

    @GetMapping("/dashboard")
    @Operation(summary = "Get platform dashboard statistics")
    public ApiResponse<SuperAdminDashboardResponse> dashboard() {
        return ApiResponse.ok("Dashboard statistics fetched successfully", superAdminService.dashboard());
    }

    @GetMapping("/activity-logs")
    @Operation(summary = "List platform activity logs with optional filters and pagination")
    public ApiResponse<PagedResponse<ActivityLogResponse>> activityLogs(
            @RequestParam(required = false) String action,
            @RequestParam(required = false) UUID collegeId,
            @RequestParam(required = false) UUID userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok("Activity logs fetched successfully",
                superAdminService.activityLogs(action, collegeId, userId, page, size));
    }
}
