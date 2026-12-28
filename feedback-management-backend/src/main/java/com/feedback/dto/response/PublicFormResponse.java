package com.feedback.dto.response;

import java.util.List;

public record PublicFormResponse(
        String collegeName,
        String title,
        String description,
        String publicToken,
        boolean allowAnonymous,
        String successMessage,
        List<PublicQuestionResponse> questions
) {
}
