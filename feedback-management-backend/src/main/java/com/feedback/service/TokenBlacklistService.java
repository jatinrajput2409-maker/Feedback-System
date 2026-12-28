package com.feedback.service;

import com.feedback.entity.RevokedToken;
import com.feedback.repository.RevokedTokenRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;

/**
 * Database backed blacklist for access tokens that were logged out before their natural expiry.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TokenBlacklistService {

    private final RevokedTokenRepository revokedTokenRepository;

    /**
     * @param expiresAt token expiry as UTC (as returned by {@code JwtService})
     */
    @Transactional
    public void revoke(String jti, LocalDateTime expiresAt) {
        if (jti == null || jti.isBlank() || expiresAt == null) {
            return;
        }
        if (revokedTokenRepository.existsByJti(jti)) {
            return;
        }
        LocalDateTime localExpiry = LocalDateTime.ofInstant(
                expiresAt.toInstant(ZoneOffset.UTC), ZoneId.systemDefault());
        revokedTokenRepository.save(RevokedToken.builder()
                .jti(jti)
                .expiresAt(localExpiry)
                .revokedAt(LocalDateTime.now())
                .build());
    }

    @Transactional(readOnly = true)
    public boolean isRevoked(String jti) {
        return jti != null && !jti.isBlank() && revokedTokenRepository.existsByJti(jti);
    }

    @Scheduled(fixedDelay = 3_600_000L, initialDelay = 3_600_000L)
    @Transactional
    public void purgeExpired() {
        int removed = revokedTokenRepository.deleteExpired(LocalDateTime.now());
        if (removed > 0) {
            log.info("Purged {} expired revoked access tokens", removed);
        }
    }
}
