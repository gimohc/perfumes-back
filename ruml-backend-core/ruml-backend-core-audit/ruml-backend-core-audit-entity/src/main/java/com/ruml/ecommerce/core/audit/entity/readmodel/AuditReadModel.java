package com.ruml.ecommerce.core.audit.entity.readmodel;

import java.time.Instant;

public record AuditReadModel(
    String id,
    String adminId,
    String adminEmail,
    String action,
    String resource,
    String resourceId,
    String beforeState,
    String afterState,
    String ipAddress,
    Instant timestamp
) {
    public AuditReadModel(String id, String adminId, String action, String resource, Instant timestamp) {
        this(id, adminId, null, action, resource, null, null, null, null, timestamp);
    }
}
