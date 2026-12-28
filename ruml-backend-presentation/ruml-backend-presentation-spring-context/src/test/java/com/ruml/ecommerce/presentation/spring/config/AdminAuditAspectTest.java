package com.ruml.ecommerce.presentation.spring.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ruml.ecommerce.core.audit.factory.request.LogAuditActionRequest;
import com.ruml.ecommerce.core.audit.usecase.LogAuditActionUseCase;
import com.ruml.ecommerce.core.auth.entity.AuthEntity;
import com.ruml.ecommerce.core.auth.identity.AuthId;
import com.ruml.ecommerce.core.auth.port.AuthPort;
import com.ruml.ecommerce.core.perfume.entity.ProductVariantEntity;
import com.ruml.ecommerce.core.perfume.port.ProductVariantPort;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContext;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContextHolder;
import com.ruml.ecommerce.presentation.controller.shared.AuditedAdminAction;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import org.aspectj.lang.ProceedingJoinPoint;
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
import static org.junit.jupiter.api.Assertions.assertNull;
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

    @Mock
    private ProductVariantPort variantPort;

    @AfterEach
    void tearDown() {
        RequesterContextHolder.clearContext();
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void recordsAuditEntryWithPreMutationStateAdminEmailResourceIdAndIp() throws Throwable {
        RequesterContextHolder.setContext(new RequesterContext("admin-1", Set.of("ROLE_ADMIN"), Locale.ENGLISH));
        AuthEntity admin = new AuthEntity(new AuthId("admin-1"), "owner@ruml.jo", "hash", "ADMIN");
        when(authPort.findById(new AuthId("admin-1"))).thenReturn(Optional.of(admin));

        ProductVariantEntity preVariant = new ProductVariantEntity(
                "var-1", "perfume-1", "50ml_amber", "RUML-OUD-50",
                50, new BigDecimal("65.00"), 12, 2, 5, true);
        when(variantPort.findById("var-1")).thenReturn(Optional.of(preVariant));

        MockHttpServletRequest httpReq = new MockHttpServletRequest("POST", "/api/admin/inventory/var-1/adjust");
        httpReq.addHeader("X-Forwarded-For", "198.51.100.7, 10.0.0.1");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(httpReq));

        Method method = DummyAdminEndpoint.class.getMethod("adjust", String.class, DummyPayload.class);
        AuditedAdminAction audited = method.getAnnotation(AuditedAdminAction.class);
        MethodSignature sig = mock(MethodSignature.class);
        when(sig.getMethod()).thenReturn(method);

        ProceedingJoinPoint pjp = mock(ProceedingJoinPoint.class);
        when(pjp.getSignature()).thenReturn(sig);
        when(pjp.getArgs()).thenReturn(new Object[]{"var-1", new DummyPayload(10, "Restock")});
        when(pjp.proceed()).thenReturn(ResponseEntity.ok(new DummyPayload(10, "Restock")));

        AdminAuditAspect aspect = new AdminAuditAspect(
                logAuditActionUseCase, authPort, new ObjectMapper(),
                null, null, variantPort, null, null, null);
        aspect.aroundAuditedAction(pjp, audited);

        ArgumentCaptor<LogAuditActionRequest> captor = ArgumentCaptor.forClass(LogAuditActionRequest.class);
        verify(logAuditActionUseCase).execute(captor.capture());

        LogAuditActionRequest captured = captor.getValue();
        assertEquals("admin-1", captured.adminId());
        assertEquals("owner@ruml.jo", captured.adminEmail());
        assertEquals("INVENTORY_ADJUST", captured.action());
        assertEquals("variant", captured.resource());
        assertEquals("var-1", captured.resourceId());
        assertEquals("198.51.100.7", captured.ipAddress());
        assertTrue(captured.beforeState().contains("\"sku\":\"RUML-OUD-50\""));
        assertTrue(captured.beforeState().contains("\"stockQuantity\":12"));
        assertFalse(captured.beforeState().contains("POST /api/admin/inventory/var-1/adjust"));
        assertTrue(captured.afterState().contains("Restock"));
        assertFalse(captured.afterState().isBlank());
    }

    @Test
    void leavesBeforeStateNullForCreateActions() throws Throwable {
        RequesterContextHolder.setContext(new RequesterContext("admin-1", Set.of("ROLE_ADMIN"), Locale.ENGLISH));
        AuthEntity admin = new AuthEntity(new AuthId("admin-1"), "owner@ruml.jo", "hash", "ADMIN");
        when(authPort.findById(new AuthId("admin-1"))).thenReturn(Optional.of(admin));

        Method method = DummyAdminEndpoint.class.getMethod("create", DummyPayload.class);
        AuditedAdminAction audited = method.getAnnotation(AuditedAdminAction.class);
        MethodSignature sig = mock(MethodSignature.class);
        when(sig.getMethod()).thenReturn(method);

        ProceedingJoinPoint pjp = mock(ProceedingJoinPoint.class);
        when(pjp.getSignature()).thenReturn(sig);
        when(pjp.getArgs()).thenReturn(new Object[]{new DummyPayload(5, "New item")});
        when(pjp.proceed()).thenReturn(ResponseEntity.ok(new DummyPayload(5, "New item")));

        AdminAuditAspect aspect = new AdminAuditAspect(logAuditActionUseCase, authPort, new ObjectMapper());
        aspect.aroundAuditedAction(pjp, audited);

        ArgumentCaptor<LogAuditActionRequest> captor = ArgumentCaptor.forClass(LogAuditActionRequest.class);
        verify(logAuditActionUseCase).execute(captor.capture());
        assertNull(captor.getValue().beforeState());
    }

    @Test
    void skipsLoggingWhenUnauthenticated() throws Throwable {
        Method method = DummyAdminEndpoint.class.getMethod("adjust", String.class, DummyPayload.class);
        AuditedAdminAction audited = method.getAnnotation(AuditedAdminAction.class);
        ProceedingJoinPoint pjp = mock(ProceedingJoinPoint.class);
        when(pjp.proceed()).thenReturn(null);

        AdminAuditAspect aspect = new AdminAuditAspect(logAuditActionUseCase, authPort, new ObjectMapper());
        aspect.aroundAuditedAction(pjp, audited);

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

        @AuditedAdminAction(action = "PROMO_CREATE", resource = "promo_code")
        public ResponseEntity<DummyPayload> create(@RequestBody DummyPayload payload) {
            return ResponseEntity.ok(payload);
        }
    }
}
