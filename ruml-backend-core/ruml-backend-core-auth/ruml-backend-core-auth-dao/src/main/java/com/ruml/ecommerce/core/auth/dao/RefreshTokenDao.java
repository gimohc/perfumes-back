package com.ruml.ecommerce.core.auth.dao;

import com.ruml.ecommerce.core.auth.entity.RefreshTokenEntity;
import java.time.Instant;
import java.util.Optional;

public interface RefreshTokenDao {
    RefreshTokenEntity save(RefreshTokenEntity entity);
    Optional<RefreshTokenEntity> findByTokenHash(String tokenHash);
    int revokeAllActiveByUserId(String userId, Instant revokedAt);
}
