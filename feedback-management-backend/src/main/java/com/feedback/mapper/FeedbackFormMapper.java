package com.feedback.mapper;

import com.feedback.config.AppProperties;
import com.feedback.dto.response.FeedbackFormResponse;
import com.feedback.dto.response.QuestionResponse;
import com.feedback.entity.FeedbackForm;
import com.feedback.entity.FeedbackQuestion;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;

@Component
@RequiredArgsConstructor
public class FeedbackFormMapper {

    private final AppProperties properties;
    private final QuestionMapper questionMapper;

    public String buildPublicUrl(String publicToken) {
        String base = properties.getFrontendUrl() == null ? "" : properties.getFrontendUrl().trim();
        while (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        String path = properties.getPublicFeedbackPath() == null ? "/feedback" : properties.getPublicFeedbackPath().trim();
        if (!path.startsWith("/")) {
            path = "/" + path;
        }
        while (path.endsWith("/") && path.length() > 1) {
            path = path.substring(0, path.length() - 1);
        }
        return base + path + "/" + publicToken;
    }

    public FeedbackFormResponse toSummary(FeedbackForm form, int questionCount, long responseCount) {
        return new FeedbackFormResponse(
                form.getId(),
                form.getCollege() != null ? form.getCollege().getId() : null,
                form.getCollege() != null ? form.getCollege().getName() : null,
                form.getTitle(),
                form.getDescription(),
                form.getStatus(),
                form.getPublicToken(),
                buildPublicUrl(form.getPublicToken()),
                form.isAllowAnonymous(),
                form.getSuccessMessage(),
                questionCount,
                responseCount,
                form.getPublishedAt(),
                form.getClosedAt(),
                form.getCreatedBy(),
                form.getCreatedAt(),
                form.getUpdatedAt(),
                null
        );
    }

    public FeedbackFormResponse toDetail(FeedbackForm form, long responseCount) {
        List<QuestionResponse> questions = form.getQuestions() == null
                ? List.of()
                : form.getQuestions().stream()
                .sorted(Comparator.comparingInt(FeedbackQuestion::getDisplayOrder))
                .map(questionMapper::toResponse)
                .toList();
        return new FeedbackFormResponse(
                form.getId(),
                form.getCollege() != null ? form.getCollege().getId() : null,
                form.getCollege() != null ? form.getCollege().getName() : null,
                form.getTitle(),
                form.getDescription(),
                form.getStatus(),
                form.getPublicToken(),
                buildPublicUrl(form.getPublicToken()),
                form.isAllowAnonymous(),
                form.getSuccessMessage(),
                questions.size(),
                responseCount,
                form.getPublishedAt(),
                form.getClosedAt(),
                form.getCreatedBy(),
                form.getCreatedAt(),
                form.getUpdatedAt(),
                questions
        );
    }
}
