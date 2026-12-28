package com.feedback.dto.response;

import java.util.List;

public record SuperAdminDashboardResponse(
        long totalColleges,
        long activeColleges,
        long inactiveColleges,
        long totalAdmins,
        long activeAdmins,
        long totalForms,
        long publishedForms,
        long totalResponses,
        List<CollegeResponse> recentColleges,
        List<ActivityLogResponse> recentActivity
) {
}
