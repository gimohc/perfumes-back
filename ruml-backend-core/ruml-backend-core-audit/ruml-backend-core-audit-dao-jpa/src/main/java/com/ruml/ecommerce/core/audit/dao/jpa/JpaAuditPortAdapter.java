package com.ruml.ecommerce.core.audit.dao.jpa;

import com.ruml.ecommerce.core.audit.entity.AuditEntity;
import com.ruml.ecommerce.core.audit.identity.AuditId;
import com.ruml.ecommerce.core.audit.port.AuditPort;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class JpaAuditPortAdapter implements AuditPort {

    private final AuditRepository repository;

    public JpaAuditPortAdapter(AuditRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<AuditEntity> findById(AuditId id) {
        return repository.findById(id);
    }

    @Override
    public AuditEntity save(AuditEntity audit) {
        return repository.save(audit);
    }
}
