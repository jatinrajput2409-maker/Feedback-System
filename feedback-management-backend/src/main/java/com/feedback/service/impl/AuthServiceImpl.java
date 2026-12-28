package com.feedback.service.impl;

import com.feedback.dto.request.ChangePasswordRequest;
import com.feedback.dto.request.LoginRequest;
import com.feedback.dto.request.RefreshTokenRequest;
import com.feedback.dto.response.AuthResponse;
import com.feedback.dto.response.UserResponse;
import com.feedback.entity.College;
import com.feedback.entity.RefreshToken;
import com.feedback.entity.User;
import com.feedback.enums.CollegeStatus;
import com.feedback.enums.RoleName;
import com.feedback.enums.UserStatus;
import com.feedback.exception.BadRequestException;
import com.feedback.exception.ForbiddenException;
import com.feedback.exception.InvalidTokenException;
import com.feedback.exception.ResourceNotFoundException;
import com.feedback.mapper.UserMapper;
import com.feedback.repository.UserRepository;
import com.feedback.security.JwtService;
import com.feedback.security.SecurityUtils;
import com.feedback.security.UserPrincipal;
import com.feedback.service.ActivityLogService;
import com.feedback.service.AuthService;
import com.feedback.service.RefreshTokenService;
import com.feedback.service.TokenBlacklistService;
import io.jsonwebtoken.JwtException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;
    private final TokenBlacklistService tokenBlacklistService;
    private final ActivityLogService activityLogService;
    private final UserMapper userMapper;

    @Override
    @Transactional
    public AuthResponse login(LoginRequest request, String ipAddress) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        User user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new BadCredentialsException("Invalid email or password."));

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new BadCredentialsException("Invalid email or password.");
        }
        ensureAccountActive(user);

        user.setLastLoginAt(LocalDateTime.now());
        userRepository.save(user);

        AuthResponse response = issueTokens(user, ipAddress);
        activityLogService.log(user.getId(), collegeIdOf(user), "LOGIN", "USER", user.getId(),
                "User logged in: " + user.getEmail(), ipAddress);
        return response;
    }

    @Override
    @Transactional(noRollbackFor = InvalidTokenException.class)
    public AuthResponse refresh(RefreshTokenRequest request, String ipAddress) {
        String rawToken = request.refreshToken().trim();

        JwtService.TokenClaims claims;
        try {
            claims = jwtService.parseRefreshToken(rawToken);
        } catch (JwtException | IllegalArgumentException ex) {
            throw new InvalidTokenException("Refresh token is invalid or expired.");
        }

        RefreshToken storedToken = refreshTokenService.validateForUse(rawToken);
        UUID ownerId = storedToken.getUser().getId();
        if (!ownerId.equals(claims.userId())) {
            throw new InvalidTokenException("Refresh token is invalid.");
        }

        User user = userRepository.findWithDetailsById(ownerId)
                .orElseThrow(() -> new InvalidTokenException("User account no longer exists."));
        ensureAccountActive(user);

        refreshTokenService.revoke(storedToken);
        return issueTokens(user, ipAddress);
    }

    @Override
    @Transactional
    public void logout(String accessToken, String ipAddress) {
        UserPrincipal principal = SecurityUtils.getCurrentUser();

        if (accessToken != null && !accessToken.isBlank()) {
            try {
                JwtService.TokenClaims claims = jwtService.parseAccessToken(accessToken);
                tokenBlacklistService.revoke(claims.jti(), claims.expiresAt());
            } catch (JwtException | IllegalArgumentException ignored) {
                // The access token is already invalid; still revoke refresh tokens below.
            }
        }

        refreshTokenService.revokeAllForUser(principal.getId());
        activityLogService.log(principal.getId(), principal.getCollegeId(), "LOGOUT", "USER", principal.getId(),
                "User logged out: " + principal.getEmail(), ipAddress);
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse me() {
        UUID userId = SecurityUtils.getCurrentUserId();
        User user = userRepository.findWithDetailsById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found."));
        return userMapper.toUserResponse(user);
    }

    @Override
    @Transactional
    public void changePassword(ChangePasswordRequest request) {
        UUID userId = SecurityUtils.getCurrentUserId();
        User user = userRepository.findWithDetailsById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found."));

        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new BadRequestException("Current password is incorrect.");
        }
        if (passwordEncoder.matches(request.newPassword(), user.getPasswordHash())) {
            throw new BadRequestException("New password must be different from the current password.");
        }

        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);
        refreshTokenService.revokeAllForUser(userId);
        activityLogService.log(userId, collegeIdOf(user), "PASSWORD_CHANGED", "USER", userId,
                "User changed password", null);
    }

    private void ensureAccountActive(User user) {
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new ForbiddenException("Your account is inactive. Contact the platform administrator.");
        }
        if (user.getRole().getName() == RoleName.COLLEGE_ADMIN) {
            College college = user.getCollege();
            if (college == null || college.getStatus() != CollegeStatus.ACTIVE) {
                throw new ForbiddenException("Your college account is inactive. Contact the platform administrator.");
            }
        }
    }

    private AuthResponse issueTokens(User user, String ipAddress) {
        UUID collegeId = collegeIdOf(user);
        String accessToken = jwtService.generateAccessToken(user.getId(), user.getRole().getName(), collegeId);
        String refreshToken = refreshTokenService.issue(user, ipAddress);
        return new AuthResponse(
                accessToken,
                refreshToken,
                "Bearer",
                jwtService.getAccessExpirationSeconds(),
                userMapper.toUserResponse(user)
        );
    }

    private UUID collegeIdOf(User user) {
        return user.getCollege() != null ? user.getCollege().getId() : null;
    }
}
