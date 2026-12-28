package com.feedback.service;

import com.feedback.dto.request.FeedbackSubmissionRequest;
import com.feedback.dto.response.PublicFormResponse;
import com.feedback.dto.response.SubmissionResponse;

public interface PublicFeedbackService {

    PublicFormResponse getPublishedForm(String publicToken, String clientIp);

    SubmissionResponse submit(String publicToken, FeedbackSubmissionRequest request, String clientIp, String userAgent);
}
