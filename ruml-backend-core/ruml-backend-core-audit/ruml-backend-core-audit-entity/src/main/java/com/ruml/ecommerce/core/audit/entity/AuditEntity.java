package com.ruml.ecommerce.core.audit.entity;

import com.ruml.ecommerce.core.shared.entity.Entity;
import com.ruml.ecommerce.core.audit.identity.AuditId;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@jakarta.persistence.Entity
@Table(name = "audit_logs")
public class AuditEntity implements Entity<AuditId> {
    
    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "id"))
    private AuditId id;

    @Column(name = "admin_id", nullable = false)
    private String adminId;

    @Column(name = "admin_email")
    private String adminEmail;

    @Column(name = "action", nullable = false)
    private String action;

    @Column(name = "resource", nullable = false)
    private String resource;

    @Column(name = "resource_id")
    private String resourceId;

    @Column(name = "before_state", columnDefinition = "text")
    private String beforeState;

    @Column(name = "after_state", columnDefinition = "text")
    private String afterState;

    @Column(name = "ip_address", length = 128)
    private String ipAddress;

    @Column(name = "timestamp", nullable = false)
    private java.time.Instant timestamp;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    protected AuditEntity() {
        // JPA requires default constructor
    }

    public AuditEntity(AuditId id, String adminId, String action, String resource) {
        this(id, adminId, null, action, resource, null, null, null, null, java.time.Instant.now());
    }

    public AuditEntity(
            AuditId id,
            String adminId,
            String adminEmail,
            String action,
            String resource,
            String resourceId,
            String beforeState,
            String afterState,
            String ipAddress,
            java.time.Instant timestamp) {
        this.id = id;
        this.adminId = adminId;
        this.adminEmail = adminEmail;
        this.action = action;
        this.resource = resource;
        this.resourceId = resourceId;
        this.beforeState = beforeState;
        this.afterState = afterState;
        this.ipAddress = ipAddress;
        this.timestamp = timestamp != null ? timestamp : java.time.Instant.now();
    }

    @Override
    public AuditId getId() {
        return id;
    }

    public String getAdminId() { return adminId; }
    public String getAdminEmail() { return adminEmail; }
    public String getAction() { return action; }
    public String getResource() { return resource; }
    public String getResourceId() { return resourceId; }
    public String getBeforeState() { return beforeState; }
    public String getAfterState() { return afterState; }
    public String getIpAddress() { return ipAddress; }
    public java.time.Instant getTimestamp() { return timestamp; }
    public Long getVersion() { return version; }
}
