package com.feedback.service;

import com.feedback.dto.request.AdminCreateRequest;
import com.feedback.dto.request.AdminStatusRequest;
import com.feedback.dto.request.ResetPasswordRequest;
import com.feedback.dto.response.AdminResponse;
import com.feedback.dto.response.ResetPasswordResponse;
import com.feedback.entity.College;
import com.feedback.entity.Role;
import com.feedback.entity.User;
import com.feedback.enums.CollegeStatus;
import com.feedback.enums.RoleName;
import com.feedback.enums.UserStatus;
import com.feedback.exception.BadRequestException;
import com.feedback.exception.DuplicateResourceException;
import com.feedback.mapper.UserMapper;
import com.feedback.repository.CollegeRepository;
import com.feedback.repository.RoleRepository;
import com.feedback.repository.UserRepository;
import com.feedback.service.impl.AdminServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminServiceImplTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private CollegeRepository collegeRepository;

    @Mock
    private RoleRepository roleRepository;

    @Mock
    private RefreshTokenService refreshTokenService;

    @Mock
    private ActivityLogService activityLogService;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);
    private AdminServiceImpl adminService;

    @BeforeEach
    void setUp() {
        adminService = new AdminServiceImpl(userRepository, collegeRepository, roleRepository,
                passwordEncoder, refreshTokenService, activityLogService, new UserMapper());
    }

    private College college(CollegeStatus status) {
        College college = College.builder()
                .name("ABC College")
                .code("ABC")
                .email("info@abc.edu")
                .status(status)
                .build();
        college.setId(UUID.randomUUID());
        return college;
    }

    private Role role(RoleName name) {
        Role role = Role.builder().name(name).description(name.name()).build();
        role.setId(UUID.randomUUID());
        return role;
    }

    private User collegeAdmin(College college) {
        User user = User.builder()
                .college(college)
                .role(role(RoleName.COLLEGE_ADMIN))
                .fullName("Existing Admin")
                .email("existing@abc.edu")
                .passwordHash(passwordEncoder.encode("OldPass@123"))
                .status(UserStatus.ACTIVE)
                .build();
        user.setId(UUID.randomUUID());
        return user;
    }

    @Test
    void createGeneratesTemporaryPasswordAndStoresOnlyItsBcryptHash() {
        College college = college(CollegeStatus.ACTIVE);
        Role adminRole = role(RoleName.COLLEGE_ADMIN);
        when(collegeRepository.findById(college.getId())).thenReturn(Optional.of(college));
        when(userRepository.existsByEmailIgnoreCase("newadmin@abc.edu")).thenReturn(false);
        when(roleRepository.findByName(RoleName.COLLEGE_ADMIN)).thenReturn(Optional.of(adminRole));
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId(UUID.randomUUID());
            return user;
        });

        AdminResponse response = adminService.create(
                new AdminCreateRequest(college.getId(), "New Admin", "NewAdmin@abc.edu", null, "9876543210", null),
                "127.0.0.1");

        assertThat(response.email()).isEqualTo("newadmin@abc.edu");
        assertThat(response.role()).isEqualTo(RoleName.COLLEGE_ADMIN);
        assertThat(response.collegeId()).isEqualTo(college.getId());
        assertThat(response.temporaryPassword()).hasSize(12);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        User saved = captor.getValue();
        assertThat(saved.getPasswordHash()).startsWith("$2").isNotEqualTo(response.temporaryPassword());
        assertThat(passwordEncoder.matches(response.temporaryPassword(), saved.getPasswordHash())).isTrue();
        verify(activityLogService).log(nullable(UUID.class), eq(college.getId()), eq("ADMIN_CREATED"),
                eq("USER"), eq(saved.getId()), anyString(), eq("127.0.0.1"));
    }

    @Test
    void createUsesProvidedPasswordAndDoesNotReturnIt() {
        College college = college(CollegeStatus.ACTIVE);
        when(collegeRepository.findById(college.getId())).thenReturn(Optional.of(college));
        when(userRepository.existsByEmailIgnoreCase("newadmin@abc.edu")).thenReturn(false);
        when(roleRepository.findByName(RoleName.COLLEGE_ADMIN)).thenReturn(Optional.of(role(RoleName.COLLEGE_ADMIN)));
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        AdminResponse response = adminService.create(
                new AdminCreateRequest(college.getId(), "New Admin", "newadmin@abc.edu", "Chosen@123", null, null),
                "10.0.0.1");

        assertThat(response.temporaryPassword()).isNull();
        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        assertThat(passwordEncoder.matches("Chosen@123", captor.getValue().getPasswordHash())).isTrue();
    }

    @Test
    void createRejectsInactiveCollegeAndDuplicateEmail() {
        College inactive = college(CollegeStatus.INACTIVE);
        when(collegeRepository.findById(inactive.getId())).thenReturn(Optional.of(inactive));

        assertThatThrownBy(() -> adminService.create(
                new AdminCreateRequest(inactive.getId(), "New Admin", "newadmin@abc.edu", null, null, null), "127.0.0.1"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("inactive college");

        College active = college(CollegeStatus.ACTIVE);
        when(collegeRepository.findById(active.getId())).thenReturn(Optional.of(active));
        when(userRepository.existsByEmailIgnoreCase("duplicate@abc.edu")).thenReturn(true);

        assertThatThrownBy(() -> adminService.create(
                new AdminCreateRequest(active.getId(), "Duplicate", "duplicate@abc.edu", null, null, null), "127.0.0.1"))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("email already exists");

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void resetPasswordGeneratesTemporaryPasswordAndRevokesSessions() {
        College college = college(CollegeStatus.ACTIVE);
        User admin = collegeAdmin(college);
        when(userRepository.findWithDetailsById(admin.getId())).thenReturn(Optional.of(admin));
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ResetPasswordResponse response = adminService.resetPassword(admin.getId(), null, "127.0.0.1");

        assertThat(response.id()).isEqualTo(admin.getId());
        assertThat(response.email()).isEqualTo("existing@abc.edu");
        assertThat(response.temporaryPassword()).hasSize(12);
        assertThat(passwordEncoder.matches(response.temporaryPassword(), admin.getPasswordHash())).isTrue();
        assertThat(passwordEncoder.matches("OldPass@123", admin.getPasswordHash())).isFalse();
        verify(refreshTokenService).revokeAllForUser(admin.getId());
        verify(activityLogService).log(nullable(UUID.class), eq(college.getId()), eq("ADMIN_PASSWORD_RESET"),
                eq("USER"), eq(admin.getId()), anyString(), eq("127.0.0.1"));
    }

    @Test
    void resetPasswordUsesExplicitNewPassword() {
        College college = college(CollegeStatus.ACTIVE);
        User admin = collegeAdmin(college);
        when(userRepository.findWithDetailsById(admin.getId())).thenReturn(Optional.of(admin));
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ResetPasswordResponse response = adminService.resetPassword(
                admin.getId(), new ResetPasswordRequest("Chosen@Pass1"), "127.0.0.1");

        assertThat(response.temporaryPassword()).isNull();
        assertThat(response.message()).isEqualTo("Password reset successfully.");
        assertThat(passwordEncoder.matches("Chosen@Pass1", admin.getPasswordHash())).isTrue();
    }

    @Test
    void deactivatingAdminRevokesRefreshTokens() {
        College college = college(CollegeStatus.ACTIVE);
        User admin = collegeAdmin(college);
        when(userRepository.findWithDetailsById(admin.getId())).thenReturn(Optional.of(admin));
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        AdminResponse response = adminService.updateStatus(
                admin.getId(), new AdminStatusRequest(UserStatus.INACTIVE), "127.0.0.1");

        assertThat(response.status()).isEqualTo(UserStatus.INACTIVE);
        verify(refreshTokenService).revokeAllForUser(admin.getId());
        verify(activityLogService).log(nullable(UUID.class), eq(college.getId()), eq("ADMIN_DEACTIVATED"),
                eq("USER"), eq(admin.getId()), anyString(), eq("127.0.0.1"));
    }
}
