package com.ruml.ecommerce.core.audit.usecase.impl;

import com.ruml.ecommerce.core.audit.entity.AuditEntity;
import com.ruml.ecommerce.core.audit.entity.readmodel.AuditReadModel;
import com.ruml.ecommerce.core.audit.factory.request.LogAuditActionRequest;
import com.ruml.ecommerce.core.audit.port.AuditPort;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DefaultLogAuditActionUseCaseTest {

    @Mock
    private AuditPort auditPort;

    @Test
    void persistsAuditEntryWithMetadataAndSanitizedSecrets() {
        when(auditPort.save(any(AuditEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        DefaultLogAuditActionUseCase useCase = new DefaultLogAuditActionUseCase(auditPort);
        AuditReadModel result = useCase.execute(new LogAuditActionRequest(
                "admin-1",
                "admin@ruml.jo",
                "USER_ROLE_UPDATE",
                "user",
                "u-42",
                "PATCH /api/admin/users/u-42/role",
                "{\"role\":\"STAFF\",\"password\":\"super-secret\",\"token\":\"jwt-xyz\"}",
                "203.0.113.10"
        ));

        ArgumentCaptor<AuditEntity> captor = ArgumentCaptor.forClass(AuditEntity.class);
        verify(auditPort).save(captor.capture());

        AuditEntity saved = captor.getValue();
        assertNotNull(saved.getId());
        assertNotNull(saved.getTimestamp());
        assertEquals("admin-1", saved.getAdminId());
        assertEquals("admin@ruml.jo", saved.getAdminEmail());
        assertEquals("USER_ROLE_UPDATE", saved.getAction());
        assertEquals("user", saved.getResource());
        assertEquals("u-42", saved.getResourceId());
        assertEquals("203.0.113.10", saved.getIpAddress());
        assertFalse(saved.getAfterState().contains("super-secret"));
        assertFalse(saved.getAfterState().contains("jwt-xyz"));
        assertTrue(saved.getAfterState().contains("[REDACTED]"));
        assertEquals(saved.getId().value(), result.id());
    }

    @Test
    void rejectsMissingRequiredFields() {
        DefaultLogAuditActionUseCase useCase = new DefaultLogAuditActionUseCase(auditPort);

        assertThrows(IllegalArgumentException.class, () -> useCase.execute(null));
        assertThrows(IllegalArgumentException.class, () -> useCase.execute(
                new LogAuditActionRequest("", "a@b.c", "ACT", "res", "1", null, null, null)));
        assertThrows(IllegalArgumentException.class, () -> useCase.execute(
                new LogAuditActionRequest("admin-1", "a@b.c", " ", "res", "1", null, null, null)));
        assertThrows(IllegalArgumentException.class, () -> useCase.execute(
                new LogAuditActionRequest("admin-1", "a@b.c", "ACT", "", "1", null, null, null)));
    }
}
