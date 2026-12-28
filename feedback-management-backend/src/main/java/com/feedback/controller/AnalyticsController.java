package com.feedback.controller;

import com.feedback.dto.response.AdminDashboardResponse;
import com.feedback.dto.response.ApiResponse;
import com.feedback.dto.response.FeedbackSummaryResponse;
import com.feedback.dto.response.FormPerformanceResponse;
import com.feedback.service.AnalyticsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
@Tag(name = "College Admin - Dashboard & Analytics", description = "College dashboard, feedback summary and form performance analytics")
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    @GetMapping("/dashboard")
    @Operation(summary = "Get the logged-in college admin dashboard")
    public ApiResponse<AdminDashboardResponse> dashboard() {
        return ApiResponse.ok("Dashboard fetched successfully", analyticsService.dashboard());
    }

    @GetMapping("/analytics/dashboard")
    @Operation(summary = "Get analytics dashboard data")
    public ApiResponse<AdminDashboardResponse> analyticsDashboard() {
        return ApiResponse.ok("Analytics fetched successfully", analyticsService.dashboard());
    }

    @GetMapping("/analytics/feedback-summary")
    @Operation(summary = "Get feedback summary with rating distribution and monthly trends, optionally for one form")
    public ApiResponse<FeedbackSummaryResponse> feedbackSummary(@RequestParam(required = false) UUID formId) {
        return ApiResponse.ok("Feedback summary fetched successfully", analyticsService.feedbackSummary(formId));
    }

    @GetMapping("/analytics/form-performance")
    @Operation(summary = "Get per-form response counts, average rating and last response date")
    public ApiResponse<List<FormPerformanceResponse>> formPerformance() {
        return ApiResponse.ok("Form performance fetched successfully", analyticsService.formPerformance());
    }
}
