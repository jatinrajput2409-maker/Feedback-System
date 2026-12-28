package com.feedback.dto.response;

import java.util.UUID;

public record QuestionOptionResponse(
        UUID id,
        String optionText,
        int displayOrder
) {
}
