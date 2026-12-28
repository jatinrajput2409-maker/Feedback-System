package com.feedback.service.impl;

import com.feedback.dto.request.QuestionOptionRequest;
import com.feedback.dto.request.QuestionRequest;
import com.feedback.dto.response.QuestionResponse;
import com.feedback.entity.FeedbackForm;
import com.feedback.entity.FeedbackOption;
import com.feedback.entity.FeedbackQuestion;
import com.feedback.enums.FormStatus;
import com.feedback.exception.BadRequestException;
import com.feedback.exception.ResourceNotFoundException;
import com.feedback.mapper.QuestionMapper;
import com.feedback.repository.FeedbackAnswerRepository;
import com.feedback.repository.FeedbackFormRepository;
import com.feedback.repository.FeedbackQuestionRepository;
import com.feedback.security.SecurityUtils;
import com.feedback.service.ActivityLogService;
import com.feedback.service.QuestionService;
import com.feedback.validation.QuestionValidator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class QuestionServiceImpl implements QuestionService {

    private final FeedbackQuestionRepository feedbackQuestionRepository;
    private final FeedbackFormRepository feedbackFormRepository;
    private final FeedbackAnswerRepository feedbackAnswerRepository;
    private final QuestionValidator questionValidator;
    private final QuestionMapper questionMapper;
    private final ActivityLogService activityLogService;

    @Override
    @Transactional
    public QuestionResponse add(UUID formId, QuestionRequest request, String ipAddress) {
        UUID collegeId = SecurityUtils.getCurrentCollegeId();
        FeedbackForm form = feedbackFormRepository.findByIdAndCollegeId(formId, collegeId)
                .orElseThrow(() -> new ResourceNotFoundException("Feedback form not found."));

        QuestionRequest normalized = questionValidator.validateAndNormalize(request);
        int displayOrder = normalized.displayOrder() != null
                ? normalized.displayOrder()
                : feedbackQuestionRepository.findMaxDisplayOrder(formId) + 1;

        FeedbackQuestion question = FeedbackQuestion.builder()
                .form(form)
                .questionText(normalized.questionText())
                .helpText(normalized.helpText())
                .questionType(normalized.questionType())
                .required(normalized.required())
                .displayOrder(displayOrder)
                .minLength(normalized.minLength())
                .maxLength(normalized.maxLength())
                .minValue(normalized.minValue())
                .maxValue(normalized.maxValue())
                .minSelections(normalized.minSelections())
                .maxSelections(normalized.maxSelections())
                .validationPattern(normalized.validationPattern())
                .build();
        applyOptions(question, normalized.options());
        // Keep both sides of the association in sync inside this transaction.
        form.getQuestions().add(question);

        FeedbackQuestion saved = feedbackQuestionRepository.save(question);
        activityLogService.log(SecurityUtils.getCurrentUserId(), collegeId, "QUESTION_CREATED", "FEEDBACK_QUESTION", saved.getId(),
                "Question added to form '" + form.getTitle() + "'", ipAddress);
        return questionMapper.toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<QuestionResponse> list(UUID formId) {
        UUID collegeId = SecurityUtils.getCurrentCollegeId();
        feedbackFormRepository.findByIdAndCollegeId(formId, collegeId)
                .orElseThrow(() -> new ResourceNotFoundException("Feedback form not found."));
        return feedbackQuestionRepository.findByFormId(formId).stream()
                .map(questionMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public QuestionResponse update(UUID questionId, QuestionRequest request, String ipAddress) {
        UUID collegeId = SecurityUtils.getCurrentCollegeId();
        FeedbackQuestion question = findForCurrentCollege(questionId, collegeId);
        QuestionRequest normalized = questionValidator.validateAndNormalize(request);

        question.setQuestionText(normalized.questionText());
        question.setHelpText(normalized.helpText());
        question.setQuestionType(normalized.questionType());
        question.setRequired(normalized.required());
        if (normalized.displayOrder() != null) {
            question.setDisplayOrder(normalized.displayOrder());
        }
        question.setMinLength(normalized.minLength());
        question.setMaxLength(normalized.maxLength());
        question.setMinValue(normalized.minValue());
        question.setMaxValue(normalized.maxValue());
        question.setMinSelections(normalized.minSelections());
        question.setMaxSelections(normalized.maxSelections());
        question.setValidationPattern(normalized.validationPattern());

        question.getOptions().clear();
        applyOptions(question, normalized.options());

        FeedbackQuestion saved = feedbackQuestionRepository.save(question);
        activityLogService.log(SecurityUtils.getCurrentUserId(), collegeId, "QUESTION_UPDATED", "FEEDBACK_QUESTION", saved.getId(),
                "Question updated in form '" + question.getForm().getTitle() + "'", ipAddress);
        return questionMapper.toResponse(saved);
    }

    @Override
    @Transactional
    public void delete(UUID questionId, String ipAddress) {
        UUID collegeId = SecurityUtils.getCurrentCollegeId();
        FeedbackQuestion question = findForCurrentCollege(questionId, collegeId);
        FeedbackForm form = question.getForm();

        if (form.getStatus() == FormStatus.PUBLISHED) {
            long remaining = feedbackQuestionRepository.countByForm_Id(form.getId());
            if (remaining <= 1) {
                throw new BadRequestException("A published form must keep at least one question. Unpublish the form first.");
            }
        }

        activityLogService.log(SecurityUtils.getCurrentUserId(), collegeId, "QUESTION_DELETED", "FEEDBACK_QUESTION", question.getId(),
                "Question deleted from form '" + form.getTitle() + "'", ipAddress);
        feedbackAnswerRepository.deleteByQuestionId(questionId);
        feedbackQuestionRepository.deleteById(questionId);
    }

    private FeedbackQuestion findForCurrentCollege(UUID questionId, UUID collegeId) {
        FeedbackQuestion question = feedbackQuestionRepository.findWithFormById(questionId)
                .orElseThrow(() -> new ResourceNotFoundException("Question not found."));
        if (question.getForm() == null
                || question.getForm().getCollege() == null
                || !question.getForm().getCollege().getId().equals(collegeId)) {
            throw new ResourceNotFoundException("Question not found.");
        }
        return question;
    }

    private void applyOptions(FeedbackQuestion question, List<QuestionOptionRequest> optionRequests) {
        if (optionRequests == null || optionRequests.isEmpty()) {
            return;
        }
        List<FeedbackOption> options = new ArrayList<>();
        int order = 0;
        for (QuestionOptionRequest optionRequest : optionRequests) {
            options.add(FeedbackOption.builder()
                    .question(question)
                    .optionText(optionRequest.optionText())
                    .displayOrder(order++)
                    .build());
        }
        question.getOptions().addAll(options);
    }
}
