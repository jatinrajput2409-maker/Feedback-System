package com.feedback.service.impl;

import com.feedback.dto.response.FeedbackResponseDto;
import com.feedback.dto.response.PagedResponse;
import com.feedback.entity.FeedbackAnswer;
import com.feedback.entity.FeedbackResponse;
import com.feedback.exception.BadRequestException;
import com.feedback.exception.ResourceNotFoundException;
import com.feedback.mapper.FeedbackResponseMapper;
import com.feedback.repository.FeedbackAnswerRepository;
import com.feedback.repository.FeedbackFormRepository;
import com.feedback.repository.FeedbackResponseRepository;
import com.feedback.security.SecurityUtils;
import com.feedback.service.FeedbackResponseService;
import com.feedback.util.PaginationUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class FeedbackResponseServiceImpl implements FeedbackResponseService {

    private final FeedbackResponseRepository feedbackResponseRepository;
    private final FeedbackFormRepository feedbackFormRepository;
    private final FeedbackAnswerRepository feedbackAnswerRepository;
    private final FeedbackResponseMapper feedbackResponseMapper;

    @Override
    @Transactional(readOnly = true)
    public PagedResponse<FeedbackResponseDto> list(UUID formId,
                                                  String search,
                                                  LocalDate from,
                                                  LocalDate to,
                                                  Double minRating,
                                                  Double maxRating,
                                                  int page,
                                                  int size) {
        UUID collegeId = SecurityUtils.getCurrentCollegeId();
        if (formId != null) {
            feedbackFormRepository.findByIdAndCollegeId(formId, collegeId)
                    .orElseThrow(() -> new ResourceNotFoundException("Feedback form not found."));
        }
        validateFilters(from, to, minRating, maxRating);

        Pageable pageable = PaginationUtils.pageable(page, size, "createdAt");
        LocalDateTime fromDate = from != null ? from.atStartOfDay() : null;
        LocalDateTime toDate = to != null ? to.plusDays(1).atStartOfDay() : null;

        Page<FeedbackResponse> result = feedbackResponseRepository.search(
                collegeId, formId, fromDate, toDate, minRating, maxRating,
                PaginationUtils.likePattern(search), pageable);
        List<FeedbackResponseDto> content = result.getContent().stream()
                .map(feedbackResponseMapper::toSummary)
                .toList();
        return PagedResponse.of(result, content);
    }

    @Override
    @Transactional(readOnly = true)
    public PagedResponse<FeedbackResponseDto> listByForm(UUID formId,
                                                         String search,
                                                         LocalDate from,
                                                         LocalDate to,
                                                         Double minRating,
                                                         Double maxRating,
                                                         int page,
                                                         int size) {
        return list(formId, search, from, to, minRating, maxRating, page, size);
    }

    @Override
    @Transactional(readOnly = true)
    public FeedbackResponseDto get(UUID responseId) {
        UUID collegeId = SecurityUtils.getCurrentCollegeId();
        FeedbackResponse response = feedbackResponseRepository.findWithFormById(responseId)
                .orElseThrow(() -> new ResourceNotFoundException("Feedback response not found."));
        if (!response.getCollegeId().equals(collegeId)) {
            throw new ResourceNotFoundException("Feedback response not found.");
        }
        List<FeedbackAnswer> answers = feedbackAnswerRepository.findByResponseId(responseId);
        return feedbackResponseMapper.toDetail(response, answers);
    }

    private void validateFilters(LocalDate from, LocalDate to, Double minRating, Double maxRating) {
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
}
