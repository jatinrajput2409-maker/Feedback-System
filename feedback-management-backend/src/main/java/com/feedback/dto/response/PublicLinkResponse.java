package com.feedback.dto.response;

import com.feedback.enums.FormStatus;

import java.util.UUID;

public record PublicLinkResponse(
        UUID formId,
        String formTitle,
        FormStatus status,
        String publicToken,
        String publicUrl,
        String qrCodeUrl,
        String qrDownloadUrl,
        boolean publiclyAccessible
) {
}
