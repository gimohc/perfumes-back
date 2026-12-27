package com.ruml.ecommerce.core.auth.usecase;

import com.ruml.ecommerce.core.auth.dao.RefreshTokenDao;
import com.ruml.ecommerce.core.auth.entity.RefreshTokenEntity;
import com.ruml.ecommerce.core.auth.factory.response.RefreshTokenRotationResult;
import com.ruml.ecommerce.core.shared.exception.DomainException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

public class RefreshTokenService {

    private static final int TOKEN_BYTES = 32;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final RefreshTokenDao refreshTokenDao;
    private final long refreshExpirationMs;

    public RefreshTokenService(RefreshTokenDao refreshTokenDao, long refreshExpirationMs) {
        if (refreshTokenDao == null) {
            throw new IllegalArgumentException("refreshTokenDao must not be null");
        }
        if (refreshExpirationMs <= 0) {
            throw new IllegalStateException("security.jwt.refresh-expiration-ms must be positive");
        }
        this.refreshTokenDao = refreshTokenDao;
        this.refreshExpirationMs = refreshExpirationMs;
    }

    public String issueRefreshToken(String userId) {
        if (userId == null || userId.isBlank()) {
            throw new IllegalArgumentException("userId must not be blank");
        }
        byte[] rawBytes = new byte[TOKEN_BYTES];
        SECURE_RANDOM.nextBytes(rawBytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(rawBytes);
        String tokenHash = sha256Hex(rawToken);
        Instant now = Instant.now();

        RefreshTokenEntity entity = new RefreshTokenEntity(
                UUID.randomUUID().toString(),
                tokenHash,
                userId,
                now.plusMillis(refreshExpirationMs),
                now);
        refreshTokenDao.save(entity);
        return rawToken;
    }

    public RefreshTokenRotationResult rotateRefreshToken(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new DomainException("INVALID_REFRESH_TOKEN", "Refresh token must not be blank");
        }
        String tokenHash = sha256Hex(rawToken);
        Instant now = Instant.now();

        RefreshTokenEntity existing = refreshTokenDao.findByTokenHash(tokenHash)
                .orElseThrow(() -> new DomainException("INVALID_REFRESH_TOKEN", "Refresh token not found"));

        if (existing.isRevoked()) {
            // Possible token reuse detected; revoke all active tokens for this user.
            refreshTokenDao.revokeAllActiveByUserId(existing.getUserId(), now);
            throw new DomainException("REFRESH_TOKEN_REVOKED", "Refresh token has been revoked");
        }

        if (existing.isExpired(now)) {
            existing.revoke(now);
            refreshTokenDao.save(existing);
            throw new DomainException("REFRESH_TOKEN_EXPIRED", "Refresh token has expired");
        }

        existing.revoke(now);
        refreshTokenDao.save(existing);

        String rotatedRawToken = issueRefreshToken(existing.getUserId());
        return new RefreshTokenRotationResult(existing.getUserId(), rotatedRawToken);
    }

    public void revokeRefreshToken(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return;
        }
        String tokenHash = sha256Hex(rawToken);
        refreshTokenDao.findByTokenHash(tokenHash).ifPresent(entity -> {
            if (!entity.isRevoked()) {
                entity.revoke(Instant.now());
                refreshTokenDao.save(entity);
            }
        });
    }

    public int revokeAllForUser(String userId) {
        if (userId == null || userId.isBlank()) {
            return 0;
        }
        return refreshTokenDao.revokeAllActiveByUserId(userId, Instant.now());
    }

    public static String sha256Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashed = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hashed);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm not available", e);
        }
    }
}
