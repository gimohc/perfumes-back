package com.ruml.ecommerce.core.audit.entity;

import com.ruml.ecommerce.core.shared.entity.Entity;
import com.ruml.ecommerce.core.audit.identity.AuditId;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Table;

@jakarta.persistence.Entity
@Table(name = "audit_logs")
public class AuditEntity implements Entity<AuditId> {
    
    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "id"))
    private AuditId id;

    @Column(name = "admin_id", nullable = false)
    private String adminId;

    @Column(name = "action", nullable = false)
    private String action;

    @Column(name = "resource", nullable = false)
    private String resource;

    @Column(name = "timestamp", nullable = false)
    private java.time.Instant timestamp;

    protected AuditEntity() {
        // JPA requires default constructor
    }

    public AuditEntity(AuditId id, String adminId, String action, String resource) {
        this.id = id;
        this.adminId = adminId;
        this.action = action;
        this.resource = resource;
        this.timestamp = java.time.Instant.now();
    }

    @Override
    public AuditId getId() {
        return id;
    }

    public String getAdminId() { return adminId; }
    public String getAction() { return action; }
    public String getResource() { return resource; }
    public java.time.Instant getTimestamp() { return timestamp; }
}
