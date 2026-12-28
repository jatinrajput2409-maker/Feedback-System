package com.feedback.dto.response;

import java.util.List;

public record FeedbackSummaryResponse(
        long totalForms,
        long publishedForms,
        long totalResponses,
        double averageRating,
        long anonymousResponses,
        long identifiedResponses,
        List<RatingCount> ratingDistribution,
        List<MonthlyTrend> monthlyTrends
) {
    public record RatingCount(int rating, long count) {
    }

    public record MonthlyTrend(String month, long responses) {
    }
}
