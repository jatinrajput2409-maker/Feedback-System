package com.feedback.service;

import com.feedback.dto.response.FeedbackResponseDto;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface ReportService {

    GeneratedReport generateFormReport(UUID formId);

    GeneratedReport generateResponsesReport(UUID formId, LocalDate from, LocalDate to,
                                            String search, Double minRating, Double maxRating);

    List<FeedbackResponseDto> previewFormReport(UUID formId);

    List<FeedbackResponseDto> previewResponsesReport(UUID formId, LocalDate from, LocalDate to,
                                                     String search, Double minRating, Double maxRating);
}
