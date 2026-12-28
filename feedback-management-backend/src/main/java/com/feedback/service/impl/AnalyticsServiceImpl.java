package com.feedback.service.impl;

import com.feedback.dto.response.AdminDashboardResponse;
import com.feedback.dto.response.FeedbackResponseDto;
import com.feedback.dto.response.FeedbackSummaryResponse;
import com.feedback.dto.response.FormPerformanceResponse;
import com.feedback.entity.FeedbackForm;
import com.feedback.enums.FormStatus;
import com.feedback.exception.ResourceNotFoundException;
import com.feedback.mapper.FeedbackResponseMapper;
import com.feedback.repository.FeedbackAnswerRepository;
import com.feedback.repository.FeedbackFormRepository;
import com.feedback.repository.FeedbackResponseRepository;
import com.feedback.security.SecurityUtils;
import com.feedback.service.AnalyticsService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AnalyticsServiceImpl implements AnalyticsService {

    private static final int TREND_MONTHS = 12;

    private final FeedbackFormRepository feedbackFormRepository;
    private final FeedbackResponseRepository feedbackResponseRepository;
    private final FeedbackAnswerRepository feedbackAnswerRepository;
    private final FeedbackResponseMapper feedbackResponseMapper;

    @Override
    @Transactional(readOnly = true)
    public AdminDashboardResponse dashboard() {
        UUID collegeId = SecurityUtils.getCurrentCollegeId();

        long totalForms = feedbackFormRepository.countByCollege_Id(collegeId);
        long publishedForms = feedbackFormRepository.countByCollege_IdAndStatus(collegeId, FormStatus.PUBLISHED);
        long draftForms = feedbackFormRepository.countByCollege_IdAndStatus(collegeId, FormStatus.DRAFT);
        long closedForms = feedbackFormRepository.countByCollege_IdAndStatus(collegeId, FormStatus.CLOSED);
        long archivedForms = feedbackFormRepository.countByCollege_IdAndStatus(collegeId, FormStatus.ARCHIVED);

        long totalResponses = feedbackResponseRepository.countFiltered(collegeId, null);
        LocalDateTime startOfMonth = LocalDate.now().withDayOfMonth(1).atStartOfDay();
        long responsesThisMonth = feedbackResponseRepository.countByCollegeIdAndCreatedAtBetween(
                collegeId, startOfMonth, LocalDateTime.now().plusSeconds(1));
        double averageRating = round2Zero(feedbackResponseRepository.averageRating(collegeId, null));

        List<FeedbackSummaryResponse.RatingCount> ratingDistribution = ratingDistribution(collegeId, null);
        List<FeedbackResponseDto> recentResponses = feedbackResponseRepository
                .findTop5ByCollegeIdOrderByCreatedAtDesc(collegeId).stream()
                .map(feedbackResponseMapper::toSummary)
                .toList();
        List<FeedbackSummaryResponse.MonthlyTrend> monthlyTrends = monthlyTrends(collegeId, null);

        return new AdminDashboardResponse(
                totalForms,
                publishedForms,
                draftForms,
                closedForms,
                archivedForms,
                totalResponses,
                responsesThisMonth,
                averageRating,
                ratingDistribution,
                recentResponses,
                monthlyTrends
        );
    }

    @Override
    @Transactional(readOnly = true)
    public FeedbackSummaryResponse feedbackSummary(UUID formId) {
        UUID collegeId = SecurityUtils.getCurrentCollegeId();

        long totalForms;
        long publishedForms;
        if (formId != null) {
            FeedbackForm form = feedbackFormRepository.findByIdAndCollegeId(formId, collegeId)
                    .orElseThrow(() -> new ResourceNotFoundException("Feedback form not found."));
            totalForms = 1;
            publishedForms = form.getStatus() == FormStatus.PUBLISHED ? 1 : 0;
        } else {
            totalForms = feedbackFormRepository.countByCollege_Id(collegeId);
            publishedForms = feedbackFormRepository.countByCollege_IdAndStatus(collegeId, FormStatus.PUBLISHED);
        }

        long totalResponses = feedbackResponseRepository.countFiltered(collegeId, formId);
        double averageRating = round2Zero(feedbackResponseRepository.averageRating(collegeId, formId));

        long anonymousResponses = 0;
        long identifiedResponses = 0;
        for (Object[] row : feedbackResponseRepository.countByAnonymous(collegeId, formId)) {
            boolean anonymous = Boolean.TRUE.equals(row[0]);
            long count = ((Number) row[1]).longValue();
            if (anonymous) {
                anonymousResponses += count;
            } else {
                identifiedResponses += count;
            }
        }

        return new FeedbackSummaryResponse(
                totalForms,
                publishedForms,
                totalResponses,
                averageRating,
                anonymousResponses,
                identifiedResponses,
                ratingDistribution(collegeId, formId),
                monthlyTrends(collegeId, formId)
        );
    }

    @Override
    @Transactional(readOnly = true)
    public List<FormPerformanceResponse> formPerformance() {
        UUID collegeId = SecurityUtils.getCurrentCollegeId();
        List<FeedbackForm> forms = feedbackFormRepository.findAllByCollege_IdOrderByCreatedAtDesc(collegeId);

        Map<UUID, FormStats> statsByForm = new HashMap<>();
        for (Object[] row : feedbackResponseRepository.summarizeByForm(collegeId)) {
            UUID formId = (UUID) row[0];
            long responses = ((Number) row[1]).longValue();
            Double averageRating = row[2] == null ? null : round2(((Number) row[2]).doubleValue());
            LocalDateTime lastResponseAt = row[3] == null ? null : toLocalDateTime(row[3]);
            if (formId != null) {
                statsByForm.put(formId, new FormStats(responses, averageRating, lastResponseAt));
            }
        }

        return forms.stream()
                .map(form -> {
                    FormStats stats = statsByForm.getOrDefault(form.getId(), new FormStats(0, null, null));
                    return new FormPerformanceResponse(
                            form.getId(),
                            form.getTitle(),
                            form.getStatus(),
                            stats.responses(),
                            stats.averageRating(),
                            stats.lastResponseAt(),
                            form.getPublishedAt()
                    );
                })
                .sorted(Comparator.comparingLong(FormPerformanceResponse::responses).reversed()
                        .thenComparing(FormPerformanceResponse::title, Comparator.nullsLast(String::compareTo)))
                .toList();
    }

    private List<FeedbackSummaryResponse.RatingCount> ratingDistribution(UUID collegeId, UUID formId) {
        long[] buckets = new long[6];
        for (Object[] row : feedbackAnswerRepository.ratingDistribution(collegeId, formId)) {
            if (row[0] == null) {
                continue;
            }
            int rating = (int) Math.round(((Number) row[0]).doubleValue());
            rating = Math.max(1, Math.min(5, rating));
            buckets[rating] += ((Number) row[1]).longValue();
        }
        List<FeedbackSummaryResponse.RatingCount> distribution = new ArrayList<>();
        for (int rating = 1; rating <= 5; rating++) {
            distribution.add(new FeedbackSummaryResponse.RatingCount(rating, buckets[rating]));
        }
        return distribution;
    }

    private List<FeedbackSummaryResponse.MonthlyTrend> monthlyTrends(UUID collegeId, UUID formId) {
        YearMonth currentMonth = YearMonth.now();
        YearMonth startMonth = currentMonth.minusMonths(TREND_MONTHS - 1);
        LocalDateTime since = startMonth.atDay(1).atStartOfDay();

        Map<YearMonth, Long> counts = new HashMap<>();
        for (Object[] row : feedbackResponseRepository.monthlyTrend(collegeId, formId, since)) {
            int year = ((Number) row[0]).intValue();
            int month = ((Number) row[1]).intValue();
            long count = ((Number) row[2]).longValue();
            counts.put(YearMonth.of(year, month), count);
        }

        List<FeedbackSummaryResponse.MonthlyTrend> trends = new ArrayList<>();
        for (YearMonth month = startMonth; !month.isAfter(currentMonth); month = month.plusMonths(1)) {
            trends.add(new FeedbackSummaryResponse.MonthlyTrend(month.toString(), counts.getOrDefault(month, 0L)));
        }
        return trends;
    }

    private LocalDateTime toLocalDateTime(Object value) {
        if (value instanceof LocalDateTime dateTime) {
            return dateTime;
        }
        if (value instanceof java.sql.Timestamp timestamp) {
            return timestamp.toLocalDateTime();
        }
        return null;
    }

    private double round2Zero(Double value) {
        return value == null ? 0.0 : round2(value);
    }

    private double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    private record FormStats(long responses, Double averageRating, LocalDateTime lastResponseAt) {
    }
}
