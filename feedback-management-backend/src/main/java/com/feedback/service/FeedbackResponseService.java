package com.feedback.service;

import com.feedback.dto.response.FeedbackResponseDto;
import com.feedback.dto.response.PagedResponse;

import java.time.LocalDate;
import java.util.UUID;

public interface FeedbackResponseService {

    PagedResponse<FeedbackResponseDto> list(UUID formId,
                                            String search,
                                            LocalDate from,
                                            LocalDate to,
                                            Double minRating,
                                            Double maxRating,
                                            int page,
                                            int size);

    PagedResponse<FeedbackResponseDto> listByForm(UUID formId,
                                                  String search,
                                                  LocalDate from,
                                                  LocalDate to,
                                                  Double minRating,
                                                  Double maxRating,
                                                  int page,
                                                  int size);

    FeedbackResponseDto get(UUID responseId);
}
