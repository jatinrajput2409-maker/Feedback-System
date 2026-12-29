package com.feedback.service.impl;

import com.feedback.dto.request.AccessControlUpdateRequest;
import com.feedback.dto.response.ActivityLogResponse;
import com.feedback.dto.response.CollegeAccessResponse;
import com.feedback.dto.response.CollegeResponse;
import com.feedback.dto.response.PagedResponse;
import com.feedback.dto.response.SuperAdminDashboardResponse;
import com.feedback.entity.College;
import com.feedback.enums.AdminModule;
import com.feedback.enums.CollegeStatus;
import com.feedback.enums.FormStatus;
import com.feedback.enums.RoleName;
import com.feedback.enums.UserStatus;
import com.feedback.exception.ResourceNotFoundException;
import com.feedback.mapper.CollegeMapper;
import com.feedback.repository.CollegeRepository;
import com.feedback.repository.FeedbackFormRepository;
import com.feedback.repository.FeedbackResponseRepository;
import com.feedback.repository.UserRepository;
import com.feedback.security.SecurityUtils;
import com.feedback.service.ActivityLogService;
import com.feedback.service.SuperAdminService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class SuperAdminServiceImpl implements SuperAdminService {

    private final CollegeRepository collegeRepository;
    private final UserRepository userRepository;
    private final FeedbackFormRepository feedbackFormRepository;
    private final FeedbackResponseRepository feedbackResponseRepository;
    private final ActivityLogService activityLogService;
    private final CollegeMapper collegeMapper;

    @Override
    @Transactional(readOnly = true)
    public SuperAdminDashboardResponse dashboard() {
        long totalColleges = collegeRepository.count();
        long activeColleges = collegeRepository.countByStatus(CollegeStatus.ACTIVE);
        long inactiveColleges = Math.max(totalColleges - activeColleges, 0);

        long totalAdmins = userRepository.countByRole_Name(RoleName.COLLEGE_ADMIN);
        long activeAdmins = userRepository.countByRole_NameAndStatus(RoleName.COLLEGE_ADMIN, UserStatus.ACTIVE);

        long totalForms = feedbackFormRepository.count();
        long publishedForms = feedbackFormRepository.countByStatus(FormStatus.PUBLISHED);
        long totalResponses = feedbackResponseRepository.count();

        List<CollegeResponse> recentColleges = collegeRepository.findTop5ByOrderByCreatedAtDesc().stream()
                .map(this::toCollegeResponse)
                .toList();
        List<ActivityLogResponse> recentActivity = activityLogService.list(null, null, null, 0, 10).content();

        return new SuperAdminDashboardResponse(
                totalColleges,
                activeColleges,
                inactiveColleges,
                totalAdmins,
                activeAdmins,
                totalForms,
                publishedForms,
                totalResponses,
                recentColleges,
                recentActivity
        );
    }

    @Override
    @Transactional(readOnly = true)
    public PagedResponse<ActivityLogResponse> activityLogs(String action, UUID collegeId, UUID userId, int page, int size) {
        return activityLogService.list(action, collegeId, userId, page, size);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CollegeAccessResponse> accessControlList() {
        return collegeRepository.findAll(Sort.by(Sort.Direction.ASC, "name")).stream()
                .map(this::toAccessResponse)
                .toList();
    }

    @Override
    @Transactional
    public CollegeAccessResponse updateAccessControl(UUID collegeId, AccessControlUpdateRequest request, String ipAddress) {
        College college = collegeRepository.findById(collegeId)
                .orElseThrow(() -> new ResourceNotFoundException("College not found."));
        String stored = AdminModule.toStoredValue(request.modules());
        college.setEnabledModules(stored);
        College saved = collegeRepository.save(college);

        activityLogService.log(SecurityUtils.getCurrentUserIdOrNull(), saved.getId(), "ACCESS_CONTROL_UPDATED", "COLLEGE", saved.getId(),
                "Module access updated for " + saved.getName() + ": " + (stored.isEmpty() ? "none" : stored), ipAddress);
        return toAccessResponse(saved);
    }

    private CollegeAccessResponse toAccessResponse(College college) {
        return new CollegeAccessResponse(
                college.getId(),
                college.getName(),
                college.getCode(),
                college.getStatus(),
                AdminModule.enabledKeys(college.getEnabledModules())
        );
    }

    private CollegeResponse toCollegeResponse(College college) {
        long adminCount = userRepository.countByCollege_Id(college.getId());
        long formCount = feedbackFormRepository.countByCollege_Id(college.getId());
        return collegeMapper.toResponse(college, adminCount, formCount);
    }
}
