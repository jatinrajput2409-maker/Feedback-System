package com.feedback.service;

import com.feedback.dto.request.QuestionRequest;
import com.feedback.dto.response.QuestionResponse;

import java.util.List;
import java.util.UUID;

public interface QuestionService {

    QuestionResponse add(UUID formId, QuestionRequest request, String ipAddress);

    List<QuestionResponse> list(UUID formId);

    QuestionResponse update(UUID questionId, QuestionRequest request, String ipAddress);

    void delete(UUID questionId, String ipAddress);
}
