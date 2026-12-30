package com.feedback.service.impl;

import com.feedback.dto.response.FeedbackAnswerDto;
import com.feedback.dto.response.FeedbackResponseDto;
import com.feedback.entity.College;
import com.feedback.entity.FeedbackAnswer;
import com.feedback.entity.FeedbackForm;
import com.feedback.entity.FeedbackResponse;
import com.feedback.exception.BadRequestException;
import com.feedback.exception.ResourceNotFoundException;
import com.feedback.mapper.FeedbackResponseMapper;
import com.feedback.repository.CollegeRepository;
import com.feedback.repository.FeedbackAnswerRepository;
import com.feedback.repository.FeedbackFormRepository;
import com.feedback.repository.FeedbackResponseRepository;
import com.feedback.security.SecurityUtils;
import com.feedback.service.GeneratedReport;
import com.feedback.service.ReportService;
import com.feedback.util.PaginationUtils;
import com.feedback.util.PdfReportUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ReportServiceImpl implements ReportService {

    private static final int MAX_REPORT_ROWS = Integer.MAX_VALUE;

    private final FeedbackFormRepository feedbackFormRepository;
    private final FeedbackResponseRepository feedbackResponseRepository;
    private final FeedbackAnswerRepository feedbackAnswerRepository;
    private final CollegeRepository collegeRepository;
    private final FeedbackResponseMapper feedbackResponseMapper;
    private final PdfReportUtil pdfReportUtil;

    @Override
    @Transactional(readOnly = true)
    public GeneratedReport generateFormReport(UUID formId) {
        UUID collegeId = SecurityUtils.getCurrentCollegeId();
        FeedbackForm form = feedbackFormRepository.findByIdAndCollegeId(formId, collegeId)
                .orElseThrow(() -> new ResourceNotFoundException("Feedback form not found."));
        College college = collegeRepository.findById(collegeId)
                .orElseThrow(() -> new ResourceNotFoundException("College not found."));

        List<FeedbackResponseDto> responses = loadResponses(collegeId, formId, null, null, null, null, null);
        PdfReportUtil.ReportModel model = new PdfReportUtil.ReportModel(
                college.getName(),
                college.getLogoUrl(),
                "Feedback Report",
                form.getTitle(),
                LocalDateTime.now(),
                responses,
                ratingDistribution(responses)
        );
        byte[] pdf = pdfReportUtil.generate(model);
        String fileName = "feedback-report-" + slugify(form.getTitle()) + "-" + LocalDate.now() + ".pdf";
        return new GeneratedReport(fileName, pdf);
    }

    @Override
    @Transactional(readOnly = true)
    public GeneratedReport generateResponsesReport(UUID formId, LocalDate from, LocalDate to,
                                                   String search, Double minRating, Double maxRating) {
        UUID collegeId = SecurityUtils.getCurrentCollegeId();
        validateResponseFilters(from, to, minRating, maxRating);

        String formTitle = "All Feedback Forms";
        if (formId != null) {
            FeedbackForm form = feedbackFormRepository.findByIdAndCollegeId(formId, collegeId)
                    .orElseThrow(() -> new ResourceNotFoundException("Feedback form not found."));
            formTitle = form.getTitle();
        }
        College college = collegeRepository.findById(collegeId)
                .orElseThrow(() -> new ResourceNotFoundException("College not found."));

        List<FeedbackResponseDto> responses = loadResponses(collegeId, formId, from, to, search, minRating, maxRating);
        PdfReportUtil.ReportModel model = new PdfReportUtil.ReportModel(
                college.getName(),
                college.getLogoUrl(),
                "Feedback Responses Report",
                formTitle,
                LocalDateTime.now(),
                responses,
                ratingDistribution(responses)
        );
        byte[] pdf = pdfReportUtil.generate(model);
        String fileName = "feedback-responses-report-" + LocalDate.now() + ".pdf";
        return new GeneratedReport(fileName, pdf);
    }

    @Override
    @Transactional(readOnly = true)
    public List<FeedbackResponseDto> previewFormReport(UUID formId) {
        UUID collegeId = SecurityUtils.getCurrentCollegeId();
        feedbackFormRepository.findByIdAndCollegeId(formId, collegeId)
                .orElseThrow(() -> new ResourceNotFoundException("Feedback form not found."));
        return loadResponses(collegeId, formId, null, null, null, null, null);
    }

    @Override
    @Transactional(readOnly = true)
    public List<FeedbackResponseDto> previewResponsesReport(UUID formId, LocalDate from, LocalDate to,
                                                            String search, Double minRating, Double maxRating) {
        UUID collegeId = SecurityUtils.getCurrentCollegeId();
        validateResponseFilters(from, to, minRating, maxRating);
        if (formId != null) {
            feedbackFormRepository.findByIdAndCollegeId(formId, collegeId)
                    .orElseThrow(() -> new ResourceNotFoundException("Feedback form not found."));
        }
        return loadResponses(collegeId, formId, from, to, search, minRating, maxRating);
    }

    private void validateResponseFilters(LocalDate from, LocalDate to, Double minRating, Double maxRating) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new BadRequestException("'from' date must be before or equal to 'to' date.");
        }
        if (minRating != null && (minRating < 1 || minRating > 5)) {
            throw new BadRequestException("minRating must be between 1 and 5.");
        }
        if (maxRating != null && (maxRating < 1 || maxRating > 5)) {
            throw new BadRequestException("maxRating must be between 1 and 5.");
        }
        if (minRating != null && maxRating != null && minRating > maxRating) {
            throw new BadRequestException("minRating cannot be greater than maxRating.");
        }
    }

    private List<FeedbackResponseDto> loadResponses(UUID collegeId, UUID formId, LocalDate from, LocalDate to,
                                                    String search, Double minRating, Double maxRating) {
        Pageable allRows = PageRequest.of(0, MAX_REPORT_ROWS, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<FeedbackResponse> page = feedbackResponseRepository.search(
                collegeId,
                formId,
                from != null ? from.atStartOfDay() : null,
                to != null ? to.plusDays(1).atStartOfDay() : null,
                minRating,
                maxRating,
                PaginationUtils.likePattern(search),
                allRows
        );
        return page.getContent().stream()
                .map(response -> {
                    List<FeedbackAnswer> answers = feedbackAnswerRepository.findByResponseId(response.getId());
                    return feedbackResponseMapper.toDetail(response, answers);
                })
                .toList();
    }

    private Map<Integer, Long> ratingDistribution(List<FeedbackResponseDto> responses) {
        Map<Integer, Long> distribution = new LinkedHashMap<>();
        for (int rating = 1; rating <= 5; rating++) {
            distribution.put(rating, 0L);
        }
        for (FeedbackResponseDto response : responses) {
            if (response.answers() == null) {
                continue;
            }
            for (FeedbackAnswerDto answer : response.answers()) {
                if (answer.ratingValue() == null) {
                    continue;
                }
                int bucket = (int) Math.round(answer.ratingValue());
                bucket = Math.max(1, Math.min(5, bucket));
                distribution.merge(bucket, 1L, Long::sum);
            }
        }
        return distribution;
    }

    private String slugify(String value) {
        if (value == null || value.isBlank()) {
            return "report";
        }
        String slug = value.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("(^-+)|(-+$)", "");
        if (slug.isEmpty()) {
            slug = "report";
        }
        return slug.length() > 40 ? slug.substring(0, 40) : slug;
    }
}
