package com.feedback.service;

import com.feedback.entity.RefreshToken;
import com.feedback.entity.User;

import java.util.UUID;

public interface RefreshTokenService {

    /**
     * Creates a signed refresh JWT and stores its SHA-256 hash in the database.
     */
    String issue(User user, String ipAddress);

    /**
     * Verifies the refresh token against the database.
     * Marks the token family as compromised when an already revoked token is reused.
     */
    RefreshToken validateForUse(String rawToken);

    void revoke(RefreshToken token);

    void revokeRaw(String rawToken);

    void revokeAllForUser(UUID userId);

    void revokeAllForCollege(UUID collegeId);

    int purgeExpired();
}
