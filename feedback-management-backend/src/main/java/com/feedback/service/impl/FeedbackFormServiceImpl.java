package com.feedback.service.impl;

import com.feedback.config.AppProperties;
import com.feedback.dto.request.FeedbackFormRequest;
import com.feedback.dto.request.FormStatusRequest;
import com.feedback.dto.response.FeedbackFormResponse;
import com.feedback.dto.response.PagedResponse;
import com.feedback.dto.response.PublicLinkResponse;
import com.feedback.entity.College;
import com.feedback.entity.FeedbackForm;
import com.feedback.enums.CollegeStatus;
import com.feedback.enums.FormStatus;
import com.feedback.exception.BadRequestException;
import com.feedback.exception.ResourceNotFoundException;
import com.feedback.mapper.FeedbackFormMapper;
import com.feedback.repository.CollegeRepository;
import com.feedback.repository.FeedbackFormRepository;
import com.feedback.repository.FeedbackQuestionRepository;
import com.feedback.repository.FeedbackResponseRepository;
import com.feedback.security.SecurityUtils;
import com.feedback.service.ActivityLogService;
import com.feedback.service.FeedbackFormService;
import com.feedback.service.QrCodeService;
import com.feedback.util.PaginationUtils;
import com.feedback.util.TokenGenerator;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class FeedbackFormServiceImpl implements FeedbackFormService {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of("title", "status", "createdAt", "updatedAt", "publishedAt");
    private static final String DEFAULT_SUCCESS_MESSAGE = "Thank you for your feedback!";
    private static final int PUBLIC_TOKEN_LENGTH = 32;

    private final FeedbackFormRepository feedbackFormRepository;
    private final FeedbackQuestionRepository feedbackQuestionRepository;
    private final FeedbackResponseRepository feedbackResponseRepository;
    private final CollegeRepository collegeRepository;
    private final QrCodeService qrCodeService;
    private final ActivityLogService activityLogService;
    private final FeedbackFormMapper feedbackFormMapper;
    private final AppProperties properties;

    @Override
    @Transactional
    public FeedbackFormResponse create(FeedbackFormRequest request, String ipAddress) {
        UUID collegeId = SecurityUtils.getCurrentCollegeId();
        College college = collegeRepository.findById(collegeId)
                .orElseThrow(() -> new ResourceNotFoundException("College not found."));

        FeedbackForm form = FeedbackForm.builder()
                .college(college)
                .title(request.title().trim())
                .description(PaginationUtils.trimToNull(request.description()))
                .status(FormStatus.DRAFT)
                .publicToken(generateUniqueToken())
                .allowAnonymous(request.allowAnonymous() == null || request.allowAnonymous())
                .successMessage(defaultSuccessMessage(request.successMessage()))
                .build();
        FeedbackForm saved = feedbackFormRepository.save(form);

        activityLogService.log(SecurityUtils.getCurrentUserId(), collegeId, "FORM_CREATED", "FEEDBACK_FORM", saved.getId(),
                "Feedback form created: " + saved.getTitle(), ipAddress);
        return feedbackFormMapper.toDetail(saved, 0);
    }

    @Override
    @Transactional(readOnly = true)
    public PagedResponse<FeedbackFormResponse> list(String search, FormStatus status, int page, int size, String sort, String direction) {
        UUID collegeId = SecurityUtils.getCurrentCollegeId();
        Pageable pageable = PaginationUtils.pageable(page, size, sort, direction, ALLOWED_SORT_FIELDS, "createdAt");
        Page<FeedbackForm> result = feedbackFormRepository.search(collegeId, status, PaginationUtils.likePattern(search), pageable);
        return PagedResponse.of(result, result.getContent().stream().map(this::toSummary).toList());
    }

    @Override
    @Transactional(readOnly = true)
    public FeedbackFormResponse get(UUID formId) {
        FeedbackForm form = findForCurrentCollege(formId);
        return feedbackFormMapper.toDetail(form, feedbackResponseRepository.countByForm_Id(formId));
    }

    @Override
    @Transactional
    public FeedbackFormResponse update(UUID formId, FeedbackFormRequest request, String ipAddress) {
        UUID collegeId = SecurityUtils.getCurrentCollegeId();
        FeedbackForm form = findForCurrentCollege(formId);

        form.setTitle(request.title().trim());
        form.setDescription(PaginationUtils.trimToNull(request.description()));
        if (request.allowAnonymous() != null) {
            form.setAllowAnonymous(request.allowAnonymous());
        }
        form.setSuccessMessage(defaultSuccessMessage(request.successMessage()));
        FeedbackForm saved = feedbackFormRepository.save(form);

        activityLogService.log(SecurityUtils.getCurrentUserId(), collegeId, "FORM_UPDATED", "FEEDBACK_FORM", saved.getId(),
                "Feedback form updated: " + saved.getTitle(), ipAddress);
        return feedbackFormMapper.toDetail(saved, feedbackResponseRepository.countByForm_Id(formId));
    }

    @Override
    @Transactional
    public void delete(UUID formId, String ipAddress) {
        UUID collegeId = SecurityUtils.getCurrentCollegeId();
        FeedbackForm form = findForCurrentCollege(formId);
        activityLogService.log(SecurityUtils.getCurrentUserId(), collegeId, "FORM_DELETED", "FEEDBACK_FORM", form.getId(),
                "Feedback form deleted: " + form.getTitle(), ipAddress);
        feedbackFormRepository.delete(form);
    }

    @Override
    @Transactional
    public FeedbackFormResponse publish(UUID formId, boolean published, String ipAddress) {
        UUID collegeId = SecurityUtils.getCurrentCollegeId();
        FeedbackForm form = findForCurrentCollege(formId);

        if (published) {
            if (form.getStatus() != FormStatus.PUBLISHED) {
                applyPublish(form);
                activityLogService.log(SecurityUtils.getCurrentUserId(), collegeId, "FORM_PUBLISHED", "FEEDBACK_FORM", form.getId(),
                        "Feedback form published: " + form.getTitle(), ipAddress);
            }
        } else if (form.getStatus() == FormStatus.PUBLISHED) {
            form.setStatus(FormStatus.DRAFT);
            form.setClosedAt(null);
            feedbackFormRepository.save(form);
            activityLogService.log(SecurityUtils.getCurrentUserId(), collegeId, "FORM_UNPUBLISHED", "FEEDBACK_FORM", form.getId(),
                    "Feedback form unpublished: " + form.getTitle(), ipAddress);
        }
        return feedbackFormMapper.toDetail(form, feedbackResponseRepository.countByForm_Id(formId));
    }

    @Override
    @Transactional
    public FeedbackFormResponse updateStatus(UUID formId, FormStatusRequest request, String ipAddress) {
        UUID collegeId = SecurityUtils.getCurrentCollegeId();
        FeedbackForm form = findForCurrentCollege(formId);
        FormStatus target = request.status();

        if (form.getStatus() != target) {
            switch (target) {
                case PUBLISHED -> applyPublish(form);
                case DRAFT -> {
                    form.setStatus(FormStatus.DRAFT);
                    form.setClosedAt(null);
                    feedbackFormRepository.save(form);
                }
                case CLOSED -> {
                    form.setStatus(FormStatus.CLOSED);
                    form.setClosedAt(LocalDateTime.now());
                    feedbackFormRepository.save(form);
                }
                case ARCHIVED -> {
                    form.setStatus(FormStatus.ARCHIVED);
                    if (form.getClosedAt() == null) {
                        form.setClosedAt(LocalDateTime.now());
                    }
                    feedbackFormRepository.save(form);
                }
            }
            activityLogService.log(SecurityUtils.getCurrentUserId(), collegeId, "FORM_STATUS_CHANGED", "FEEDBACK_FORM", form.getId(),
                    "Feedback form '" + form.getTitle() + "' status changed to " + form.getStatus(), ipAddress);
        }
        return feedbackFormMapper.toDetail(form, feedbackResponseRepository.countByForm_Id(formId));
    }

    @Override
    @Transactional(readOnly = true)
    public PublicLinkResponse getPublicLink(UUID formId) {
        FeedbackForm form = findForCurrentCollege(formId);
        String publicUrl = feedbackFormMapper.buildPublicUrl(form.getPublicToken());
        boolean collegeActive = form.getCollege() != null && form.getCollege().getStatus() == CollegeStatus.ACTIVE;
        boolean publiclyAccessible = collegeActive && form.getStatus() == FormStatus.PUBLISHED;
        String qrBase = "/api/admin/feedback-forms/" + form.getId();
        return new PublicLinkResponse(
                form.getId(),
                form.getTitle(),
                form.getStatus(),
                form.getPublicToken(),
                publicUrl,
                qrBase + "/qr",
                qrBase + "/qr/download",
                publiclyAccessible
        );
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] getQrCode(UUID formId, Integer size) {
        FeedbackForm form = findForCurrentCollege(formId);
        String publicUrl = feedbackFormMapper.buildPublicUrl(form.getPublicToken());
        int dimension = size != null ? size : properties.getQrDefaultSize();
        return qrCodeService.generatePng(publicUrl, dimension);
    }

    private void applyPublish(FeedbackForm form) {
        if (form.getStatus() == FormStatus.ARCHIVED) {
            throw new BadRequestException("Archived feedback forms cannot be published.");
        }
        long questionCount = feedbackQuestionRepository.countByForm_Id(form.getId());
        if (questionCount == 0) {
            throw new BadRequestException("Cannot publish a feedback form without questions.");
        }
        form.setStatus(FormStatus.PUBLISHED);
        if (form.getPublishedAt() == null) {
            form.setPublishedAt(LocalDateTime.now());
        }
        form.setClosedAt(null);
        feedbackFormRepository.save(form);
    }

    private FeedbackForm findForCurrentCollege(UUID formId) {
        UUID collegeId = SecurityUtils.getCurrentCollegeId();
        return feedbackFormRepository.findByIdAndCollegeId(formId, collegeId)
                .orElseThrow(() -> new ResourceNotFoundException("Feedback form not found."));
    }

    private FeedbackFormResponse toSummary(FeedbackForm form) {
        int questionCount = (int) feedbackQuestionRepository.countByForm_Id(form.getId());
        long responseCount = feedbackResponseRepository.countByForm_Id(form.getId());
        return feedbackFormMapper.toSummary(form, questionCount, responseCount);
    }

    private String generateUniqueToken() {
        for (int attempt = 0; attempt < 5; attempt++) {
            String token = TokenGenerator.randomToken(PUBLIC_TOKEN_LENGTH);
            if (!feedbackFormRepository.existsByPublicToken(token)) {
                return token;
            }
        }
        throw new IllegalStateException("Could not generate a unique public token.");
    }

    private String defaultSuccessMessage(String value) {
        String trimmed = PaginationUtils.trimToNull(value);
        return trimmed == null ? DEFAULT_SUCCESS_MESSAGE : trimmed;
    }
}
