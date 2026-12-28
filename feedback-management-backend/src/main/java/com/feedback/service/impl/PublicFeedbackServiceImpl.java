package com.feedback.service.impl;

import com.feedback.dto.request.FeedbackSubmissionRequest;
import com.feedback.dto.response.PublicFormResponse;
import com.feedback.dto.response.PublicQuestionResponse;
import com.feedback.dto.response.SubmissionResponse;
import com.feedback.entity.College;
import com.feedback.entity.FeedbackAnswer;
import com.feedback.entity.FeedbackForm;
import com.feedback.entity.FeedbackQuestion;
import com.feedback.entity.FeedbackResponse;
import com.feedback.enums.CollegeStatus;
import com.feedback.enums.FormStatus;
import com.feedback.exception.BadRequestException;
import com.feedback.exception.ResourceNotFoundException;
import com.feedback.mapper.QuestionMapper;
import com.feedback.repository.FeedbackAnswerRepository;
import com.feedback.repository.FeedbackFormRepository;
import com.feedback.repository.FeedbackQuestionRepository;
import com.feedback.repository.FeedbackResponseRepository;
import com.feedback.service.ActivityLogService;
import com.feedback.service.PublicFeedbackService;
import com.feedback.service.RateLimitService;
import com.feedback.util.RequestUtils;
import com.feedback.validation.AnswerValidator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PublicFeedbackServiceImpl implements PublicFeedbackService {

    private static final String DEFAULT_SUCCESS_MESSAGE = "Thank you for your feedback!";

    private final FeedbackFormRepository feedbackFormRepository;
    private final FeedbackQuestionRepository feedbackQuestionRepository;
    private final FeedbackResponseRepository feedbackResponseRepository;
    private final FeedbackAnswerRepository feedbackAnswerRepository;
    private final ActivityLogService activityLogService;
    private final RateLimitService rateLimitService;
    private final AnswerValidator answerValidator;
    private final QuestionMapper questionMapper;

    @Override
    @Transactional(readOnly = true)
    public PublicFormResponse getPublishedForm(String publicToken, String clientIp) {
        rateLimitService.checkPublicLimit(clientIp);
        FeedbackForm form = loadAvailableForm(publicToken);
        return toPublicFormResponse(form);
    }

    @Override
    @Transactional
    public SubmissionResponse submit(String publicToken, FeedbackSubmissionRequest request, String clientIp, String userAgent) {
        rateLimitService.checkPublicLimit(clientIp);

        if (request.website() != null && !request.website().isBlank()) {
            throw new BadRequestException("Submission rejected.");
        }

        FeedbackForm form = loadAvailableForm(publicToken);
        List<FeedbackQuestion> questions = feedbackQuestionRepository.findByFormId(form.getId());
        if (questions.isEmpty()) {
            throw new BadRequestException("This feedback form has no questions.");
        }

        AnswerValidator.ValidationResult validated = answerValidator.validate(request, questions, form.isAllowAnonymous());

        FeedbackResponse response = FeedbackResponse.builder()
                .form(form)
                .collegeId(form.getCollege().getId())
                .respondentName(validated.respondentName())
                .respondentEmail(validated.respondentEmail())
                .anonymous(validated.anonymous())
                .averageRating(validated.averageRating())
                .ipAddress(RequestUtils.truncate(clientIp, 64))
                .userAgent(RequestUtils.truncate(userAgent, 500))
                .build();
        FeedbackResponse savedResponse = feedbackResponseRepository.save(response);

        Map<UUID, FeedbackQuestion> questionsById = questions.stream()
                .collect(Collectors.toMap(FeedbackQuestion::getId, Function.identity()));
        List<FeedbackAnswer> answers = new ArrayList<>();
        for (AnswerValidator.ValidatedAnswer answer : validated.answers()) {
            FeedbackQuestion question = questionsById.get(answer.questionId());
            answers.add(FeedbackAnswer.builder()
                    .response(savedResponse)
                    .question(question)
                    .answerText(answer.answerText())
                    .numericValue(answer.numericValue())
                    .ratingValue(answer.ratingValue())
                    .selectedOptionIds(answer.selectedOptionIds())
                    .build());
        }
        feedbackAnswerRepository.saveAll(answers);

        activityLogService.log(null, form.getCollege().getId(), "FEEDBACK_SUBMITTED", "FEEDBACK_RESPONSE", savedResponse.getId(),
                "Feedback submitted for form: " + form.getTitle(), clientIp);

        String message = form.getSuccessMessage() != null && !form.getSuccessMessage().isBlank()
                ? form.getSuccessMessage()
                : DEFAULT_SUCCESS_MESSAGE;
        return new SubmissionResponse(savedResponse.getId(), message, savedResponse.getCreatedAt());
    }

    private FeedbackForm loadAvailableForm(String publicToken) {
        if (publicToken == null || publicToken.isBlank()) {
            throw new ResourceNotFoundException("Feedback form not found.");
        }
        FeedbackForm form = feedbackFormRepository.findByPublicToken(publicToken.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Feedback form not found."));

        College college = form.getCollege();
        if (college == null || college.getStatus() != CollegeStatus.ACTIVE) {
            throw new ResourceNotFoundException("Feedback form not found.");
        }
        if (form.getStatus() == FormStatus.CLOSED) {
            throw new BadRequestException("This feedback form is closed and no longer accepts responses.");
        }
        if (form.getStatus() != FormStatus.PUBLISHED) {
            throw new ResourceNotFoundException("Feedback form not found.");
        }
        return form;
    }

    private PublicFormResponse toPublicFormResponse(FeedbackForm form) {
        List<PublicQuestionResponse> questions = feedbackQuestionRepository.findByFormId(form.getId()).stream()
                .map(questionMapper::toPublicResponse)
                .toList();
        String successMessage = form.getSuccessMessage() != null && !form.getSuccessMessage().isBlank()
                ? form.getSuccessMessage()
                : DEFAULT_SUCCESS_MESSAGE;
        return new PublicFormResponse(
                form.getCollege().getName(),
                form.getTitle(),
                form.getDescription(),
                form.getPublicToken(),
                form.isAllowAnonymous(),
                successMessage,
                questions
        );
    }
}
