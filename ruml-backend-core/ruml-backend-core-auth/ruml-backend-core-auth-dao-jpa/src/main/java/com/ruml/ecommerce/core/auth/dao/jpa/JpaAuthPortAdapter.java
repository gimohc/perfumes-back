package com.ruml.ecommerce.core.auth.dao.jpa;

import com.ruml.ecommerce.core.auth.entity.AuthEntity;
import com.ruml.ecommerce.core.auth.identity.AuthId;
import com.ruml.ecommerce.core.auth.port.AuthPort;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class JpaAuthPortAdapter implements AuthPort {

    private final AuthRepository repository;

    public JpaAuthPortAdapter(AuthRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<AuthEntity> findByEmail(String email) {
        return repository.findByEmail(email);
    }

    @Override
    public Optional<AuthEntity> findById(AuthId id) {
        return repository.findById(id);
    }
}
