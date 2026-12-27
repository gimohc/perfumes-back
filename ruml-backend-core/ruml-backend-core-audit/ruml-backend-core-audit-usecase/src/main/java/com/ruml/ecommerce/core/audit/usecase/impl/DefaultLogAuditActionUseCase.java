package com.ruml.ecommerce.core.audit.usecase.impl;

import com.ruml.ecommerce.core.audit.entity.AuditEntity;
import com.ruml.ecommerce.core.audit.entity.readmodel.AuditReadModel;
import com.ruml.ecommerce.core.audit.factory.request.LogAuditActionRequest;
import com.ruml.ecommerce.core.audit.identity.AuditId;
import com.ruml.ecommerce.core.audit.port.AuditPort;
import com.ruml.ecommerce.core.audit.usecase.LogAuditActionUseCase;
import java.time.Instant;
import java.util.UUID;
import java.util.regex.Pattern;

public class DefaultLogAuditActionUseCase implements LogAuditActionUseCase {

    private static final int MAX_STATE_LENGTH = 2000;
    private static final Pattern JSON_SECRET_PATTERN = Pattern.compile(
            "(?i)(\"(?:password|newPassword|currentPassword|secret|token|accessToken|refreshToken|apiKey|authorization|cookie|cardNumber|cvv|pin|resetToken|verificationToken|webhookSecret)\"\\s*:\\s*)\"[^\"]*\"");
    private static final Pattern KEY_VALUE_SECRET_PATTERN = Pattern.compile(
            "(?i)((?:password|newPassword|currentPassword|secret|token|accessToken|refreshToken|apiKey|authorization|cookie|cardNumber|cvv|pin|resetToken|verificationToken|webhookSecret)\\s*[=:]\\s*)([^\\s,}&\\]]+)");

    private final AuditPort auditPort;

    public DefaultLogAuditActionUseCase(AuditPort auditPort) {
        this.auditPort = auditPort;
    }

    @Override
    public AuditReadModel execute(LogAuditActionRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Audit action request must not be null");
        }
        String adminId = requireNonBlank(request.adminId(), "adminId");
        String action = requireNonBlank(request.action(), "action");
        String resource = requireNonBlank(request.resource(), "resource");

        AuditEntity entity = new AuditEntity(
                new AuditId(UUID.randomUUID().toString()),
                adminId,
                normalize(request.adminEmail()),
                action,
                resource,
                normalize(request.resourceId()),
                sanitizeState(request.beforeState()),
                sanitizeState(request.afterState()),
                normalize(request.ipAddress()),
                Instant.now());

        AuditEntity saved = auditPort.save(entity);
        return new AuditReadModel(
                saved.getId().value(),
                saved.getAdminId(),
                saved.getAdminEmail(),
                saved.getAction(),
                saved.getResource(),
                saved.getResourceId(),
                saved.getBeforeState(),
                saved.getAfterState(),
                saved.getIpAddress(),
                saved.getTimestamp());
    }

    public static String sanitizeState(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String redacted = JSON_SECRET_PATTERN.matcher(raw).replaceAll("$1\"[REDACTED]\"");
        redacted = KEY_VALUE_SECRET_PATTERN.matcher(redacted).replaceAll("$1[REDACTED]");
        if (redacted.length() > MAX_STATE_LENGTH) {
            return redacted.substring(0, MAX_STATE_LENGTH) + "...[TRUNCATED]";
        }
        return redacted;
    }

    private static String requireNonBlank(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
        return value.trim();
    }

    private static String normalize(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }
}
