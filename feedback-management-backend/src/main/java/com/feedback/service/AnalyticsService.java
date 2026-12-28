package com.feedback.service;

import com.feedback.dto.response.AdminDashboardResponse;
import com.feedback.dto.response.FeedbackSummaryResponse;
import com.feedback.dto.response.FormPerformanceResponse;

import java.util.List;
import java.util.UUID;

public interface AnalyticsService {

    AdminDashboardResponse dashboard();

    FeedbackSummaryResponse feedbackSummary(UUID formId);

    List<FormPerformanceResponse> formPerformance();
}
