package com.feedback.dto.response;

import java.util.List;

public record AdminDashboardResponse(
        long totalForms,
        long publishedForms,
        long draftForms,
        long closedForms,
        long archivedForms,
        long totalResponses,
        long responsesThisMonth,
        double averageRating,
        List<FeedbackSummaryResponse.RatingCount> ratingDistribution,
        List<FeedbackResponseDto> recentResponses,
        List<FeedbackSummaryResponse.MonthlyTrend> monthlyTrends
) {
}
