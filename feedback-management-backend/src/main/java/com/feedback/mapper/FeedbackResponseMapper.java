package com.feedback.mapper;

import com.feedback.dto.response.FeedbackAnswerDto;
import com.feedback.dto.response.FeedbackResponseDto;
import com.feedback.entity.FeedbackAnswer;
import com.feedback.entity.FeedbackForm;
import com.feedback.entity.FeedbackQuestion;
import com.feedback.entity.FeedbackResponse;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Component
public class FeedbackResponseMapper {

    public FeedbackResponseDto toSummary(FeedbackResponse response) {
        FeedbackForm form = response.getForm();
        return new FeedbackResponseDto(
                response.getId(),
                form != null ? form.getId() : null,
                form != null ? form.getTitle() : null,
                response.getCollegeId(),
                response.getRespondentName(),
                response.getRespondentEmail(),
                response.isAnonymous(),
                response.getAverageRating(),
                response.getCreatedAt(),
                null
        );
    }

    public FeedbackResponseDto toDetail(FeedbackResponse response, List<FeedbackAnswer> answers) {
        FeedbackForm form = response.getForm();
        List<FeedbackAnswerDto> answerDtos = answers == null
                ? List.of()
                : answers.stream()
                .filter(answer -> answer.getQuestion() != null)
                .sorted(Comparator.comparingInt(answer -> answer.getQuestion().getDisplayOrder()))
                .map(answer -> {
                    FeedbackQuestion question = answer.getQuestion();
                    return new FeedbackAnswerDto(
                            question.getId(),
                            question.getQuestionText(),
                            question.getQuestionType(),
                            answer.getAnswerText(),
                            answer.getNumericValue(),
                            answer.getRatingValue(),
                            parseOptionIds(answer.getSelectedOptionIds())
                    );
                })
                .toList();

        return new FeedbackResponseDto(
                response.getId(),
                form != null ? form.getId() : null,
                form != null ? form.getTitle() : null,
                response.getCollegeId(),
                response.getRespondentName(),
                response.getRespondentEmail(),
                response.isAnonymous(),
                response.getAverageRating(),
                response.getCreatedAt(),
                answerDtos
        );
    }

    public List<UUID> parseOptionIds(String csv) {
        if (csv == null || csv.isBlank()) {
            return List.of();
        }
        List<UUID> ids = new ArrayList<>();
        for (String part : csv.split(",")) {
            String trimmed = part.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            try {
                ids.add(UUID.fromString(trimmed));
            } catch (IllegalArgumentException ignored) {
                // Ignore malformed legacy values instead of failing the whole response.
            }
        }
        return ids;
    }
}
