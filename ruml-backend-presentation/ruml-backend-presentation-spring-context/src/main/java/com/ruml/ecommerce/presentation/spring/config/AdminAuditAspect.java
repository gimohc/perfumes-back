package com.ruml.ecommerce.presentation.spring.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ruml.ecommerce.core.audit.factory.request.LogAuditActionRequest;
import com.ruml.ecommerce.core.audit.usecase.LogAuditActionUseCase;
import com.ruml.ecommerce.core.auth.identity.AuthId;
import com.ruml.ecommerce.core.auth.port.AuthPort;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContext;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContextHolder;
import com.ruml.ecommerce.presentation.controller.shared.AuditedAdminAction;
import jakarta.servlet.http.HttpServletRequest;
import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.util.LinkedHashMap;
import java.util.Map;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@Aspect
@Component
@Order(Ordered.LOWEST_PRECEDENCE - 10)
public class AdminAuditAspect {

    private static final Logger log = LoggerFactory.getLogger(AdminAuditAspect.class);

    private final LogAuditActionUseCase logAuditActionUseCase;
    private final AuthPort authPort;
    private final ObjectMapper objectMapper;

    public AdminAuditAspect(
            LogAuditActionUseCase logAuditActionUseCase,
            AuthPort authPort,
            ObjectMapper objectMapper) {
        this.logAuditActionUseCase = logAuditActionUseCase;
        this.authPort = authPort;
        this.objectMapper = objectMapper;
    }

    @AfterReturning(pointcut = "@annotation(audited)", returning = "result")
    public void recordAuditLog(JoinPoint joinPoint, AuditedAdminAction audited, Object result) {
        String adminId = resolveAdminId();
        if (adminId == null || adminId.isBlank()) {
            log.warn("Skipping audit log for action {} on {}: missing authenticated admin ID",
                    audited.action(), audited.resource());
            return;
        }

        try {
            String adminEmail = resolveAdminEmail(adminId);
            String resourceId = resolveResourceId(joinPoint, result);
            String requestSummary = serializeRequestBody(joinPoint);
            String responseSummary = serializeResponseBody(result);
            HttpServletRequest request = currentRequest();
            String beforeState = request != null ? request.getMethod() + " " + request.getRequestURI() : null;
            String afterState = buildAfterState(requestSummary, responseSummary);
            String ipAddress = resolveClientIp(request);

            logAuditActionUseCase.execute(new LogAuditActionRequest(
                    adminId,
                    adminEmail,
                    audited.action(),
                    audited.resource(),
                    resourceId,
                    beforeState,
                    afterState,
                    ipAddress));
        } catch (Exception ex) {
            log.error("Failed to record admin audit log for action {} on {}: {}",
                    audited.action(), audited.resource(), ex.getMessage(), ex);
        }
    }

    private String resolveAdminId() {
        RequesterContext ctx = RequesterContextHolder.getContext();
        if (ctx != null && ctx.userId() != null && !ctx.userId().isBlank()) {
            return ctx.userId();
        }
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getPrincipal())) {
            return auth.getName();
        }
        return null;
    }

    private String resolveAdminEmail(String adminId) {
        try {
            return authPort.findById(new AuthId(adminId))
                    .map(a -> a.getEmail())
                    .orElse(null);
        } catch (Exception ex) {
            return null;
        }
    }

    private String resolveResourceId(JoinPoint joinPoint, Object result) {
        MethodSignature sig = (MethodSignature) joinPoint.getSignature();
        Method method = sig.getMethod();
        Parameter[] params = method.getParameters();
        Object[] args = joinPoint.getArgs();

        for (int i = 0; i < params.length; i++) {
            PathVariable pv = params[i].getAnnotation(PathVariable.class);
            if (pv != null && args[i] != null) {
                return String.valueOf(args[i]);
            }
        }

        Object body = unwrapBody(result);
        if (body != null) {
            for (String accessor : new String[]{"id", "orderId", "variantId", "storeId", "quoteId", "getId"}) {
                try {
                    Method m = body.getClass().getMethod(accessor);
                    Object val = m.invoke(body);
                    if (val != null && !String.valueOf(val).isBlank()) {
                        return String.valueOf(val);
                    }
                } catch (Exception ignored) {
                    // try next accessor
                }
            }
        }
        return null;
    }

    private String serializeRequestBody(JoinPoint joinPoint) {
        MethodSignature sig = (MethodSignature) joinPoint.getSignature();
        Parameter[] params = sig.getMethod().getParameters();
        Object[] args = joinPoint.getArgs();

        for (int i = 0; i < params.length; i++) {
            if (params[i].getAnnotation(RequestBody.class) != null && args[i] != null) {
                return safeJson(args[i]);
            }
        }
        return null;
    }

    private String serializeResponseBody(Object result) {
        Object body = unwrapBody(result);
        if (body == null) {
            return null;
        }
        return safeJson(body);
    }

    private String buildAfterState(String requestSummary, String responseSummary) {
        if (requestSummary == null && responseSummary == null) {
            return null;
        }
        Map<String, String> state = new LinkedHashMap<>();
        if (requestSummary != null) {
            state.put("request", requestSummary);
        }
        if (responseSummary != null) {
            state.put("response", responseSummary);
        }
        try {
            return objectMapper.writeValueAsString(state);
        } catch (Exception ex) {
            return responseSummary != null ? responseSummary : requestSummary;
        }
    }

    private String safeJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception ex) {
            return obj.getClass().getSimpleName();
        }
    }

    private static Object unwrapBody(Object result) {
        if (result instanceof ResponseEntity<?> re) {
            return re.getBody();
        }
        return result;
    }

    private static HttpServletRequest currentRequest() {
        RequestAttributes attrs = RequestContextHolder.getRequestAttributes();
        if (attrs instanceof ServletRequestAttributes sra) {
            return sra.getRequest();
        }
        return null;
    }

    private static String resolveClientIp(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
