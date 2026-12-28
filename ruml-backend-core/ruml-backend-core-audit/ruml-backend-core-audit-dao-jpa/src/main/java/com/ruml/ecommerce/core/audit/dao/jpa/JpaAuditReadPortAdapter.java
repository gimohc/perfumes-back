package com.ruml.ecommerce.core.audit.dao.jpa;

import com.ruml.ecommerce.core.audit.entity.AuditEntity;
import com.ruml.ecommerce.core.audit.entity.readmodel.AuditReadModel;
import com.ruml.ecommerce.core.audit.port.AuditReadPort;
import com.ruml.ecommerce.core.shared.dao.pagination.PaginationMapper;
import com.ruml.ecommerce.core.shared.entity.pagination.PageQuery;
import com.ruml.ecommerce.core.shared.entity.pagination.PageResult;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

@Repository
public class JpaAuditReadPortAdapter implements AuditReadPort {

    private final AuditRepository repository;

    public JpaAuditReadPortAdapter(AuditRepository repository) {
        this.repository = repository;
    }

    @Override
    public PageResult<AuditReadModel> findAuditLogs(PageQuery query) {
        Pageable pageable = PaginationMapper.toPageable(query, PaginationMapper.AUDIT_SORT_FIELDS);
        Page<AuditEntity> page = repository.findAll(pageable);
        return PaginationMapper.toPageResult(page, JpaAuditReadPortAdapter::toReadModel);
    }

    private static AuditReadModel toReadModel(AuditEntity entity) {
        return new AuditReadModel(
                entity.getId().value(),
                entity.getAdminId(),
                entity.getAdminEmail(),
                entity.getAction(),
                entity.getResource(),
                entity.getResourceId(),
                entity.getBeforeState(),
                entity.getAfterState(),
                entity.getIpAddress(),
                entity.getTimestamp()
        );
    }
}
