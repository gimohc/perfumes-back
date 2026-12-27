package com.ruml.ecommerce.core.auth.dao.jpa;

import com.ruml.ecommerce.core.auth.dao.RefreshTokenDao;
import com.ruml.ecommerce.core.auth.entity.RefreshTokenEntity;
import java.time.Instant;
import java.util.Optional;
import org.springframework.stereotype.Component;

@Component
public class JpaRefreshTokenDao implements RefreshTokenDao {

    private final RefreshTokenRepository repository;

    public JpaRefreshTokenDao(RefreshTokenRepository repository) {
        this.repository = repository;
    }

    @Override
    public RefreshTokenEntity save(RefreshTokenEntity entity) {
        return repository.save(entity);
    }

    @Override
    public Optional<RefreshTokenEntity> findByTokenHash(String tokenHash) {
        return repository.findByTokenHash(tokenHash);
    }

    @Override
    public int revokeAllActiveByUserId(String userId, Instant revokedAt) {
        return repository.revokeAllActiveByUserId(userId, revokedAt);
    }
}
