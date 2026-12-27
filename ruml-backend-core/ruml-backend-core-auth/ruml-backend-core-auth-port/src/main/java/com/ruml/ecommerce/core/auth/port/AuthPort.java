package com.ruml.ecommerce.core.auth.port;

import com.ruml.ecommerce.core.auth.entity.AuthEntity;
import com.ruml.ecommerce.core.auth.identity.AuthId;
import java.util.Optional;

public interface AuthPort {
    Optional<AuthEntity> findByEmail(String email);
    Optional<AuthEntity> findById(AuthId id);
    default Optional<AuthEntity> findByVerificationToken(String token) { return Optional.empty(); }
    default Optional<AuthEntity> findByResetToken(String token) { return Optional.empty(); }
    default boolean existsByEmailIgnoreCase(String email) { return findByEmail(email).isPresent(); }
    default AuthEntity save(AuthEntity auth) { throw new UnsupportedOperationException("save not implemented"); }
}
