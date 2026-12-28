package com.feedback.mapper;

import com.feedback.dto.response.PublicQuestionResponse;
import com.feedback.dto.response.QuestionOptionResponse;
import com.feedback.dto.response.QuestionResponse;
import com.feedback.entity.FeedbackOption;
import com.feedback.entity.FeedbackQuestion;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;

@Component
public class QuestionMapper {

    public QuestionOptionResponse toOptionResponse(FeedbackOption option) {
        return new QuestionOptionResponse(option.getId(), option.getOptionText(), option.getDisplayOrder());
    }

    public List<QuestionOptionResponse> toOptionResponses(FeedbackQuestion question) {
        if (question.getOptions() == null) {
            return List.of();
        }
        return question.getOptions().stream()
                .sorted(Comparator.comparingInt(FeedbackOption::getDisplayOrder))
                .map(this::toOptionResponse)
                .toList();
    }

    public QuestionResponse toResponse(FeedbackQuestion question) {
        return new QuestionResponse(
                question.getId(),
                question.getForm() != null ? question.getForm().getId() : null,
                question.getQuestionText(),
                question.getHelpText(),
                question.getQuestionType(),
                question.isRequired(),
                question.getDisplayOrder(),
                question.getMinLength(),
                question.getMaxLength(),
                question.getMinValue(),
                question.getMaxValue(),
                question.getMinSelections(),
                question.getMaxSelections(),
                question.getValidationPattern(),
                toOptionResponses(question)
        );
    }

    public PublicQuestionResponse toPublicResponse(FeedbackQuestion question) {
        return new PublicQuestionResponse(
                question.getId(),
                question.getQuestionText(),
                question.getHelpText(),
                question.getQuestionType(),
                question.isRequired(),
                question.getDisplayOrder(),
                question.getMinLength(),
                question.getMaxLength(),
                question.getMinValue(),
                question.getMaxValue(),
                question.getMinSelections(),
                question.getMaxSelections(),
                question.getValidationPattern(),
                toOptionResponses(question)
        );
    }
}
