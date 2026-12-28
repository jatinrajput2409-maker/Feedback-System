package com.feedback.dto.request;

public record PublishRequest(
        Boolean published
) {
    public boolean isPublishedOrDefault() {
        return published == null || published;
    }
}
