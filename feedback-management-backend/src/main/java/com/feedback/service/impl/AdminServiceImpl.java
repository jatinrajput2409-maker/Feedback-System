package com.feedback.service.impl;

import com.feedback.dto.request.AdminCreateRequest;
import com.feedback.dto.request.AdminStatusRequest;
import com.feedback.dto.request.AdminUpdateRequest;
import com.feedback.dto.request.ResetPasswordRequest;
import com.feedback.dto.response.AdminResponse;
import com.feedback.dto.response.PagedResponse;
import com.feedback.dto.response.ResetPasswordResponse;
import com.feedback.entity.College;
import com.feedback.entity.Role;
import com.feedback.entity.User;
import com.feedback.enums.CollegeStatus;
import com.feedback.enums.RoleName;
import com.feedback.enums.UserStatus;
import com.feedback.exception.BadRequestException;
import com.feedback.exception.DuplicateResourceException;
import com.feedback.exception.ResourceNotFoundException;
import com.feedback.mapper.UserMapper;
import com.feedback.repository.CollegeRepository;
import com.feedback.repository.RoleRepository;
import com.feedback.repository.UserRepository;
import com.feedback.security.SecurityUtils;
import com.feedback.service.ActivityLogService;
import com.feedback.service.AdminService;
import com.feedback.service.RefreshTokenService;
import com.feedback.util.PaginationUtils;
import com.feedback.util.TokenGenerator;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AdminServiceImpl implements AdminService {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of("fullName", "email", "status", "createdAt", "lastLoginAt");
    private static final int GENERATED_PASSWORD_LENGTH = 12;

    private final UserRepository userRepository;
    private final CollegeRepository collegeRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final RefreshTokenService refreshTokenService;
    private final ActivityLogService activityLogService;
    private final UserMapper userMapper;

    @Override
    @Transactional
    public AdminResponse create(AdminCreateRequest request, String ipAddress) {
        College college = collegeRepository.findById(request.collegeId())
                .orElseThrow(() -> new ResourceNotFoundException("College not found."));
        if (college.getStatus() != CollegeStatus.ACTIVE) {
            throw new BadRequestException("Cannot create an administrator for an inactive college.");
        }

        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new DuplicateResourceException("An account with this email already exists.");
        }

        Role role = roleRepository.findByName(RoleName.COLLEGE_ADMIN)
                .orElseThrow(() -> new IllegalStateException("COLLEGE_ADMIN role is not configured."));

        String providedPassword = PaginationUtils.trimToNull(request.password());
        String rawPassword = providedPassword != null ? providedPassword : TokenGenerator.randomPassword(GENERATED_PASSWORD_LENGTH);
        UserStatus status = request.status() != null ? request.status() : UserStatus.ACTIVE;

        User admin = User.builder()
                .college(college)
                .role(role)
                .fullName(request.fullName().trim())
                .email(email)
                .passwordHash(passwordEncoder.encode(rawPassword))
                .phone(PaginationUtils.trimToNull(request.phone()))
                .status(status)
                .build();
        User saved = userRepository.save(admin);

        activityLogService.log(SecurityUtils.getCurrentUserIdOrNull(), college.getId(), "ADMIN_CREATED", "USER", saved.getId(),
                "College administrator created: " + saved.getEmail() + " for " + college.getName(), ipAddress);
        return userMapper.toAdminResponse(saved, providedPassword == null ? rawPassword : null);
    }

    @Override
    @Transactional(readOnly = true)
    public PagedResponse<AdminResponse> list(String search, UUID collegeId, UserStatus status, int page, int size, String sort, String direction) {
        Pageable pageable = PaginationUtils.pageable(page, size, sort, direction, ALLOWED_SORT_FIELDS, "createdAt");
        Page<User> result = userRepository.searchAdmins(RoleName.COLLEGE_ADMIN, collegeId, status,
                PaginationUtils.likePattern(search), pageable);
        return PagedResponse.of(result, result.getContent().stream()
                .map(user -> userMapper.toAdminResponse(user, null))
                .toList());
    }

    @Override
    @Transactional
    public AdminResponse update(UUID adminId, AdminUpdateRequest request, String ipAddress) {
        User admin = findCollegeAdmin(adminId);
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmailIgnoreCaseAndIdNot(email, adminId)) {
            throw new DuplicateResourceException("An account with this email already exists.");
        }

        if (request.collegeId() != null && (admin.getCollege() == null || !request.collegeId().equals(admin.getCollege().getId()))) {
            College college = collegeRepository.findById(request.collegeId())
                    .orElseThrow(() -> new ResourceNotFoundException("College not found."));
            if (college.getStatus() != CollegeStatus.ACTIVE) {
                throw new BadRequestException("Cannot assign an administrator to an inactive college.");
            }
            admin.setCollege(college);
            refreshTokenService.revokeAllForUser(adminId);
        }

        admin.setFullName(request.fullName().trim());
        admin.setEmail(email);
        admin.setPhone(PaginationUtils.trimToNull(request.phone()));
        User saved = userRepository.save(admin);

        UUID collegeId = saved.getCollege() != null ? saved.getCollege().getId() : null;
        activityLogService.log(SecurityUtils.getCurrentUserIdOrNull(), collegeId, "ADMIN_UPDATED", "USER", saved.getId(),
                "College administrator updated: " + saved.getEmail(), ipAddress);
        return userMapper.toAdminResponse(saved, null);
    }

    @Override
    @Transactional
    public AdminResponse updateStatus(UUID adminId, AdminStatusRequest request, String ipAddress) {
        User admin = findCollegeAdmin(adminId);
        UserStatus target = request.status();
        if (admin.getStatus() != target) {
            admin.setStatus(target);
            admin = userRepository.save(admin);
            if (target == UserStatus.INACTIVE) {
                refreshTokenService.revokeAllForUser(adminId);
            }
            UUID collegeId = admin.getCollege() != null ? admin.getCollege().getId() : null;
            activityLogService.log(SecurityUtils.getCurrentUserIdOrNull(), collegeId,
                    target == UserStatus.ACTIVE ? "ADMIN_ACTIVATED" : "ADMIN_DEACTIVATED",
                    "USER", adminId, "College administrator " + admin.getEmail() + " set to " + target, ipAddress);
        }
        return userMapper.toAdminResponse(admin, null);
    }

    @Override
    @Transactional
    public ResetPasswordResponse resetPassword(UUID adminId, ResetPasswordRequest request, String ipAddress) {
        User admin = findCollegeAdmin(adminId);
        String providedPassword = request == null ? null : PaginationUtils.trimToNull(request.newPassword());
        boolean generated = providedPassword == null;
        String rawPassword = generated ? TokenGenerator.randomPassword(GENERATED_PASSWORD_LENGTH) : providedPassword;

        admin.setPasswordHash(passwordEncoder.encode(rawPassword));
        userRepository.save(admin);
        refreshTokenService.revokeAllForUser(adminId);

        UUID collegeId = admin.getCollege() != null ? admin.getCollege().getId() : null;
        activityLogService.log(SecurityUtils.getCurrentUserIdOrNull(), collegeId, "ADMIN_PASSWORD_RESET", "USER", adminId,
                "Password reset for college administrator: " + admin.getEmail(), ipAddress);

        return new ResetPasswordResponse(
                admin.getId(),
                admin.getEmail(),
                generated ? rawPassword : null,
                generated
                        ? "Password reset successfully. Share the temporary password securely with the administrator."
                        : "Password reset successfully."
        );
    }

    private User findCollegeAdmin(UUID adminId) {
        return userRepository.findWithDetailsById(adminId)
                .filter(user -> user.getRole() != null && user.getRole().getName() == RoleName.COLLEGE_ADMIN)
                .orElseThrow(() -> new ResourceNotFoundException("College administrator not found."));
    }
}
