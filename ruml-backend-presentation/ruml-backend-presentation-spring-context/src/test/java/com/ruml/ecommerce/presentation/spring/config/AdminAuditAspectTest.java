package com.ruml.ecommerce.presentation.spring.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ruml.ecommerce.core.audit.factory.request.LogAuditActionRequest;
import com.ruml.ecommerce.core.audit.usecase.LogAuditActionUseCase;
import com.ruml.ecommerce.core.auth.entity.AuthEntity;
import com.ruml.ecommerce.core.auth.identity.AuthId;
import com.ruml.ecommerce.core.auth.port.AuthPort;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContext;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContextHolder;
import com.ruml.ecommerce.presentation.controller.shared.AuditedAdminAction;
import java.lang.reflect.Method;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.reflect.MethodSignature;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminAuditAspectTest {

    @Mock
    private LogAuditActionUseCase logAuditActionUseCase;

    @Mock
    private AuthPort authPort;

    @AfterEach
    void tearDown() {
        RequesterContextHolder.clearContext();
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void recordsAuditEntryWithAdminEmailResourceIdAndIp() throws Exception {
        RequesterContextHolder.setContext(new RequesterContext("admin-1", Set.of("ROLE_ADMIN"), Locale.ENGLISH));
        AuthEntity admin = new AuthEntity(new AuthId("admin-1"), "owner@ruml.jo", "hash", "ADMIN");
        when(authPort.findById(new AuthId("admin-1"))).thenReturn(Optional.of(admin));

        MockHttpServletRequest httpReq = new MockHttpServletRequest("POST", "/api/admin/inventory/var-1/adjust");
        httpReq.addHeader("X-Forwarded-For", "198.51.100.7, 10.0.0.1");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(httpReq));

        Method method = DummyAdminEndpoint.class.getMethod("adjust", String.class, DummyPayload.class);
        AuditedAdminAction audited = method.getAnnotation(AuditedAdminAction.class);
        MethodSignature sig = mock(MethodSignature.class);
        when(sig.getMethod()).thenReturn(method);

        JoinPoint jp = mock(JoinPoint.class);
        when(jp.getSignature()).thenReturn(sig);
        when(jp.getArgs()).thenReturn(new Object[]{"var-1", new DummyPayload(10, "Restock")});

        AdminAuditAspect aspect = new AdminAuditAspect(logAuditActionUseCase, authPort, new ObjectMapper());
        aspect.recordAuditLog(jp, audited, ResponseEntity.ok(new DummyPayload(10, "Restock")));

        ArgumentCaptor<LogAuditActionRequest> captor = ArgumentCaptor.forClass(LogAuditActionRequest.class);
        verify(logAuditActionUseCase).execute(captor.capture());

        LogAuditActionRequest captured = captor.getValue();
        assertEquals("admin-1", captured.adminId());
        assertEquals("owner@ruml.jo", captured.adminEmail());
        assertEquals("INVENTORY_ADJUST", captured.action());
        assertEquals("variant", captured.resource());
        assertEquals("var-1", captured.resourceId());
        assertEquals("198.51.100.7", captured.ipAddress());
        assertEquals("POST /api/admin/inventory/var-1/adjust", captured.beforeState());
        assertTrue(captured.afterState().contains("Restock"));
        assertFalse(captured.afterState().isBlank());
    }

    @Test
    void skipsLoggingWhenUnauthenticated() throws Exception {
        Method method = DummyAdminEndpoint.class.getMethod("adjust", String.class, DummyPayload.class);
        AuditedAdminAction audited = method.getAnnotation(AuditedAdminAction.class);
        JoinPoint jp = mock(JoinPoint.class);

        AdminAuditAspect aspect = new AdminAuditAspect(logAuditActionUseCase, authPort, new ObjectMapper());
        aspect.recordAuditLog(jp, audited, null);

        verify(logAuditActionUseCase, never()).execute(any());
    }

    record DummyPayload(int delta, String reason) {}

    static class DummyAdminEndpoint {
        @AuditedAdminAction(action = "INVENTORY_ADJUST", resource = "variant")
        public ResponseEntity<DummyPayload> adjust(
                @PathVariable String variantId,
                @RequestBody DummyPayload payload) {
            return ResponseEntity.ok(payload);
        }
    }
}
