package com.feedback.service.impl;

import com.feedback.dto.request.CollegeCreateRequest;
import com.feedback.dto.request.CollegeStatusRequest;
import com.feedback.dto.request.CollegeUpdateRequest;
import com.feedback.dto.response.CollegeResponse;
import com.feedback.dto.response.PagedResponse;
import com.feedback.entity.College;
import com.feedback.enums.CollegeStatus;
import com.feedback.exception.DuplicateResourceException;
import com.feedback.exception.ResourceNotFoundException;
import com.feedback.mapper.CollegeMapper;
import com.feedback.repository.CollegeRepository;
import com.feedback.repository.FeedbackFormRepository;
import com.feedback.repository.UserRepository;
import com.feedback.security.SecurityUtils;
import com.feedback.service.ActivityLogService;
import com.feedback.service.CollegeService;
import com.feedback.service.RefreshTokenService;
import com.feedback.util.PaginationUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CollegeServiceImpl implements CollegeService {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of("name", "code", "status", "createdAt", "updatedAt");

    private final CollegeRepository collegeRepository;
    private final UserRepository userRepository;
    private final FeedbackFormRepository feedbackFormRepository;
    private final RefreshTokenService refreshTokenService;
    private final ActivityLogService activityLogService;
    private final CollegeMapper collegeMapper;

    @Override
    @Transactional
    public CollegeResponse create(CollegeCreateRequest request, String ipAddress) {
        String code = request.code().trim().toUpperCase(Locale.ROOT);
        String email = request.email().trim().toLowerCase(Locale.ROOT);

        if (collegeRepository.existsByCodeIgnoreCase(code)) {
            throw new DuplicateResourceException("A college with code '" + code + "' already exists.");
        }
        if (collegeRepository.existsByEmailIgnoreCase(email)) {
            throw new DuplicateResourceException("A college with this email already exists.");
        }

        College college = College.builder()
                .name(request.name().trim())
                .code(code)
                .email(email)
                .phone(PaginationUtils.trimToNull(request.phone()))
                .address(PaginationUtils.trimToNull(request.address()))
                .city(PaginationUtils.trimToNull(request.city()))
                .state(PaginationUtils.trimToNull(request.state()))
                .country(PaginationUtils.trimToNull(request.country()))
                .website(PaginationUtils.trimToNull(request.website()))
                .logoUrl(PaginationUtils.trimToNull(request.logoUrl()))
                .status(CollegeStatus.ACTIVE)
                .build();
        College saved = collegeRepository.save(college);

        activityLogService.log(SecurityUtils.getCurrentUserIdOrNull(), saved.getId(), "COLLEGE_CREATED", "COLLEGE", saved.getId(),
                "College onboarded: " + saved.getName() + " (" + saved.getCode() + ")", ipAddress);
        return collegeMapper.toResponse(saved, 0, 0);
    }

    @Override
    @Transactional(readOnly = true)
    public PagedResponse<CollegeResponse> list(String search, CollegeStatus status, int page, int size, String sort, String direction) {
        Pageable pageable = PaginationUtils.pageable(page, size, sort, direction, ALLOWED_SORT_FIELDS, "createdAt");
        Page<College> result = collegeRepository.search(PaginationUtils.likePattern(search), status, pageable);
        return PagedResponse.of(result, result.getContent().stream().map(this::toResponse).toList());
    }

    @Override
    @Transactional(readOnly = true)
    public CollegeResponse get(UUID collegeId) {
        return toResponse(findCollege(collegeId));
    }

    @Override
    @Transactional
    public CollegeResponse update(UUID collegeId, CollegeUpdateRequest request, String ipAddress) {
        College college = findCollege(collegeId);
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (collegeRepository.existsByEmailIgnoreCaseAndIdNot(email, collegeId)) {
            throw new DuplicateResourceException("A college with this email already exists.");
        }

        college.setName(request.name().trim());
        college.setEmail(email);
        college.setPhone(PaginationUtils.trimToNull(request.phone()));
        college.setAddress(PaginationUtils.trimToNull(request.address()));
        college.setCity(PaginationUtils.trimToNull(request.city()));
        college.setState(PaginationUtils.trimToNull(request.state()));
        college.setCountry(PaginationUtils.trimToNull(request.country()));
        college.setWebsite(PaginationUtils.trimToNull(request.website()));
        college.setLogoUrl(PaginationUtils.trimToNull(request.logoUrl()));
        College saved = collegeRepository.save(college);

        activityLogService.log(SecurityUtils.getCurrentUserIdOrNull(), saved.getId(), "COLLEGE_UPDATED", "COLLEGE", saved.getId(),
                "College details updated: " + saved.getName(), ipAddress);
        return toResponse(saved);
    }

    @Override
    @Transactional
    public CollegeResponse updateStatus(UUID collegeId, CollegeStatusRequest request, String ipAddress) {
        College college = findCollege(collegeId);
        CollegeStatus target = request.status();

        if (college.getStatus() != target) {
            college.setStatus(target);
            college = collegeRepository.save(college);
            if (target == CollegeStatus.INACTIVE) {
                refreshTokenService.revokeAllForCollege(collegeId);
            }
            activityLogService.log(SecurityUtils.getCurrentUserIdOrNull(), collegeId,
                    target == CollegeStatus.ACTIVE ? "COLLEGE_ACTIVATED" : "COLLEGE_DEACTIVATED",
                    "COLLEGE", collegeId,
                    "College " + college.getName() + " set to " + target, ipAddress);
        }
        return toResponse(college);
    }

    @Override
    @Transactional
    public void delete(UUID collegeId, String ipAddress) {
        College college = findCollege(collegeId);
        refreshTokenService.revokeAllForCollege(collegeId);
        activityLogService.log(SecurityUtils.getCurrentUserIdOrNull(), collegeId, "COLLEGE_DELETED", "COLLEGE", collegeId,
                "College deleted: " + college.getName() + " (" + college.getCode() + ")", ipAddress);
        collegeRepository.delete(college);
    }

    private College findCollege(UUID collegeId) {
        return collegeRepository.findById(collegeId)
                .orElseThrow(() -> new ResourceNotFoundException("College not found."));
    }

    private CollegeResponse toResponse(College college) {
        long adminCount = userRepository.countByCollege_Id(college.getId());
        long formCount = feedbackFormRepository.countByCollege_Id(college.getId());
        return collegeMapper.toResponse(college, adminCount, formCount);
    }
}
