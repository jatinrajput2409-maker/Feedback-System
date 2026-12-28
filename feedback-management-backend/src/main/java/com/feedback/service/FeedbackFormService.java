package com.feedback.service;

import com.feedback.dto.request.FeedbackFormRequest;
import com.feedback.dto.request.FormStatusRequest;
import com.feedback.dto.response.FeedbackFormResponse;
import com.feedback.dto.response.PagedResponse;
import com.feedback.dto.response.PublicLinkResponse;
import com.feedback.enums.FormStatus;

import java.util.UUID;

public interface FeedbackFormService {

    FeedbackFormResponse create(FeedbackFormRequest request, String ipAddress);

    PagedResponse<FeedbackFormResponse> list(String search, FormStatus status, int page, int size, String sort, String direction);

    FeedbackFormResponse get(UUID formId);

    FeedbackFormResponse update(UUID formId, FeedbackFormRequest request, String ipAddress);

    void delete(UUID formId, String ipAddress);

    FeedbackFormResponse publish(UUID formId, boolean published, String ipAddress);

    FeedbackFormResponse updateStatus(UUID formId, FormStatusRequest request, String ipAddress);

    PublicLinkResponse getPublicLink(UUID formId);

    byte[] getQrCode(UUID formId, Integer size);
}
