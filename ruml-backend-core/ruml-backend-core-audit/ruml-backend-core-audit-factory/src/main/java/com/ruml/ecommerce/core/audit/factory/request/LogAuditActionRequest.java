package com.ruml.ecommerce.core.audit.factory.request;

public record LogAuditActionRequest(
    String adminId,
    String adminEmail,
    String action,
    String resource,
    String resourceId,
    String beforeState,
    String afterState,
    String ipAddress
) {}
