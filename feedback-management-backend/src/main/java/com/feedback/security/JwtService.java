package com.feedback.security;

import com.feedback.config.AppProperties;
import com.feedback.enums.RoleName;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtBuilder;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Date;
import java.util.UUID;

/**
 * Creates and validates signed HMAC-SHA JWT access and refresh tokens.
 */
@Service
public class JwtService {

    public static final String TYPE_ACCESS = "access";
    public static final String TYPE_REFRESH = "refresh";

    private static final String CLAIM_TYPE = "type";
    private static final String CLAIM_ROLE = "role";
    private static final String CLAIM_COLLEGE_ID = "collegeId";

    private final SecretKey signingKey;
    private final long accessExpirationMs;
    private final long refreshExpirationMs;

    public JwtService(AppProperties properties) {
        String secret = properties.getJwt().getSecret();
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("JWT_SECRET must be set and must contain at least 32 bytes (256 bits).");
        }
        this.signingKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.accessExpirationMs = properties.getJwt().getAccessExpiration();
        this.refreshExpirationMs = properties.getJwt().getRefreshExpiration();
    }

    public String generateAccessToken(UUID userId, RoleName role, UUID collegeId) {
        Instant now = Instant.now();
        JwtBuilder builder = Jwts.builder()
                .id(UUID.randomUUID().toString())
                .subject(userId.toString())
                .claim(CLAIM_TYPE, TYPE_ACCESS)
                .claim(CLAIM_ROLE, role.name())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusMillis(accessExpirationMs)))
                .signWith(signingKey);
        if (collegeId != null) {
            builder.claim(CLAIM_COLLEGE_ID, collegeId.toString());
        }
        return builder.compact();
    }

    public String generateRefreshToken(UUID userId) {
        Instant now = Instant.now();
        return Jwts.builder()
                .id(UUID.randomUUID().toString())
                .subject(userId.toString())
                .claim(CLAIM_TYPE, TYPE_REFRESH)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusMillis(refreshExpirationMs)))
                .signWith(signingKey)
                .compact();
    }

    /**
     * Validates the signature, expiration and token type, then returns the token claims.
     *
     * @throws JwtException if the token is invalid, expired or has the wrong type
     */
    public TokenClaims parseAccessToken(String token) {
        return parse(token, TYPE_ACCESS);
    }

    /**
     * @throws JwtException if the token is invalid, expired or is not a refresh token
     */
    public TokenClaims parseRefreshToken(String token) {
        return parse(token, TYPE_REFRESH);
    }

    private TokenClaims parse(String token, String expectedType) {
        Claims claims = Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();

        String type = claims.get(CLAIM_TYPE, String.class);
        if (!expectedType.equals(type)) {
            throw new JwtException("Unexpected JWT token type");
        }

        UUID userId;
        try {
            userId = UUID.fromString(claims.getSubject());
        } catch (Exception ex) {
            throw new JwtException("Invalid JWT subject");
        }

        RoleName role = null;
        String roleClaim = claims.get(CLAIM_ROLE, String.class);
        if (roleClaim != null) {
            try {
                role = RoleName.valueOf(roleClaim);
            } catch (IllegalArgumentException ex) {
                throw new JwtException("Invalid JWT role claim");
            }
        }

        UUID collegeId = null;
        String collegeClaim = claims.get(CLAIM_COLLEGE_ID, String.class);
        if (collegeClaim != null) {
            try {
                collegeId = UUID.fromString(collegeClaim);
            } catch (IllegalArgumentException ex) {
                throw new JwtException("Invalid JWT college claim");
            }
        }

        Date expiration = claims.getExpiration();
        if (expiration == null) {
            throw new JwtException("JWT expiration is missing");
        }
        LocalDateTime expiresAt = LocalDateTime.ofInstant(expiration.toInstant(), ZoneOffset.UTC);
        return new TokenClaims(userId, claims.getId(), expiresAt, role, collegeId, type);
    }

    public long getAccessExpirationSeconds() {
        return accessExpirationMs / 1000;
    }

    public long getAccessExpirationMs() {
        return accessExpirationMs;
    }

    public long getRefreshExpirationMs() {
        return refreshExpirationMs;
    }

    public record TokenClaims(
            UUID userId,
            String jti,
            LocalDateTime expiresAt,
            RoleName role,
            UUID collegeId,
            String type
    ) {
    }
}
