package com.feedback.service.impl;

import com.feedback.entity.RefreshToken;
import com.feedback.entity.User;
import com.feedback.exception.InvalidTokenException;
import com.feedback.repository.RefreshTokenRepository;
import com.feedback.security.JwtService;
import com.feedback.service.RefreshTokenService;
import com.feedback.util.RequestUtils;
import com.feedback.util.TokenGenerator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class RefreshTokenServiceImpl implements RefreshTokenService {

    private final RefreshTokenRepository refreshTokenRepository;
    private final JwtService jwtService;

    @Override
    @Transactional
    public String issue(User user, String ipAddress) {
        String rawToken = jwtService.generateRefreshToken(user.getId());
        RefreshToken entity = RefreshToken.builder()
                .user(user)
                .tokenHash(TokenGenerator.sha256Hex(rawToken))
                .expiresAt(LocalDateTime.now().plus(Duration.ofMillis(jwtService.getRefreshExpirationMs())))
                .revoked(false)
                .ipAddress(RequestUtils.truncate(ipAddress, 64))
                .build();
        refreshTokenRepository.save(entity);
        return rawToken;
    }

    @Override
    @Transactional(noRollbackFor = InvalidTokenException.class)
    public RefreshToken validateForUse(String rawToken) {
        String hash = TokenGenerator.sha256Hex(rawToken);
        RefreshToken token = refreshTokenRepository.findByTokenHash(hash)
                .orElseThrow(() -> new InvalidTokenException("Invalid refresh token."));
        LocalDateTime now = LocalDateTime.now();

        if (token.isRevoked()) {
            UUID userId = token.getUser().getId();
            refreshTokenRepository.revokeAllByUserId(userId, now);
            log.warn("Refresh token reuse detected for user {}. All sessions revoked.", userId);
            throw new InvalidTokenException("Refresh token has already been used. All sessions have been revoked.");
        }
        if (token.getExpiresAt().isBefore(now)) {
            token.setRevoked(true);
            token.setRevokedAt(now);
            refreshTokenRepository.save(token);
            throw new InvalidTokenException("Refresh token has expired. Please log in again.");
        }
        return token;
    }

    @Override
    @Transactional
    public void revoke(RefreshToken token) {
        if (token == null || token.isRevoked()) {
            return;
        }
        token.setRevoked(true);
        token.setRevokedAt(LocalDateTime.now());
        refreshTokenRepository.save(token);
    }

    @Override
    @Transactional
    public void revokeRaw(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return;
        }
        refreshTokenRepository.findByTokenHash(TokenGenerator.sha256Hex(rawToken))
                .ifPresent(this::revoke);
    }

    @Override
    @Transactional
    public void revokeAllForUser(UUID userId) {
        if (userId != null) {
            refreshTokenRepository.revokeAllByUserId(userId, LocalDateTime.now());
        }
    }

    @Override
    @Transactional
    public void revokeAllForCollege(UUID collegeId) {
        if (collegeId != null) {
            refreshTokenRepository.revokeAllByCollegeId(collegeId, LocalDateTime.now());
        }
    }

    @Override
    @Transactional
    public int purgeExpired() {
        LocalDateTime now = LocalDateTime.now();
        return refreshTokenRepository.deleteExpired(now, now.minusDays(7));
    }

    @Scheduled(fixedDelay = 3_600_000L, initialDelay = 3_600_000L)
    @Transactional
    public void scheduledPurge() {
        int removed = purgeExpired();
        if (removed > 0) {
            log.info("Purged {} expired or revoked refresh tokens", removed);
        }
    }
}
