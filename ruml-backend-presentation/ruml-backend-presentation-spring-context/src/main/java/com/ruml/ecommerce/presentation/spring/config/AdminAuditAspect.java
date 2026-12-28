package com.ruml.ecommerce.presentation.spring.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ruml.ecommerce.core.audit.factory.request.LogAuditActionRequest;
import com.ruml.ecommerce.core.audit.usecase.LogAuditActionUseCase;
import com.ruml.ecommerce.core.auth.entity.AuthEntity;
import com.ruml.ecommerce.core.auth.identity.AuthId;
import com.ruml.ecommerce.core.auth.port.AuthPort;
import com.ruml.ecommerce.core.b2b.entity.B2BQuoteEntity;
import com.ruml.ecommerce.core.b2b.entity.B2BQuoteId;
import com.ruml.ecommerce.core.b2b.port.B2BQuotePort;
import com.ruml.ecommerce.core.order.entity.OrderEntity;
import com.ruml.ecommerce.core.order.identity.OrderId;
import com.ruml.ecommerce.core.order.port.OrderPort;
import com.ruml.ecommerce.core.perfume.entity.PerfumeEntity;
import com.ruml.ecommerce.core.perfume.entity.ProductVariantEntity;
import com.ruml.ecommerce.core.perfume.identity.PerfumeId;
import com.ruml.ecommerce.core.perfume.port.PerfumePort;
import com.ruml.ecommerce.core.perfume.port.ProductVariantPort;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContext;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContextHolder;
import com.ruml.ecommerce.core.store.entity.StoreEntity;
import com.ruml.ecommerce.core.store.identity.StoreId;
import com.ruml.ecommerce.core.store.port.StorePort;
import com.ruml.ecommerce.presentation.controller.shared.AuditedAdminAction;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Table;
import jakarta.persistence.metamodel.EntityType;
import jakarta.servlet.http.HttpServletRequest;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Parameter;
import java.math.BigDecimal;
import java.time.temporal.Temporal;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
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
    private static final String DEFAULT_STORE_ID = "store-uuid-0001";
    private static final Map<String, String> RESOURCE_TABLES = Map.of(
            "promo_code", "promo_codes",
            "review", "reviews",
            "car_freshener", "car_fresheners",
            "scent_note", "scent_notes",
            "offer", "offers",
            "bottle", "bottles",
            "contact_message", "contact_messages");
    private static final Set<String> SENSITIVE_FIELDS = Set.of(
            "password", "passwordHash", "resetToken", "verificationToken",
            "resetTokenExpiresAt", "verificationTokenExpiresAt");

    private final LogAuditActionUseCase logAuditActionUseCase;
    private final AuthPort authPort;
    private final ObjectMapper objectMapper;
    private final OrderPort orderPort;
    private final PerfumePort perfumePort;
    private final ProductVariantPort variantPort;
    private final StorePort storePort;
    private final B2BQuotePort b2bQuotePort;
    private final EntityManager entityManager;

    public AdminAuditAspect(
            LogAuditActionUseCase logAuditActionUseCase,
            AuthPort authPort,
            ObjectMapper objectMapper) {
        this(
                logAuditActionUseCase,
                authPort,
                objectMapper,
                (OrderPort) null,
                (PerfumePort) null,
                (ProductVariantPort) null,
                (StorePort) null,
                (B2BQuotePort) null,
                (EntityManager) null);
    }

    AdminAuditAspect(
            LogAuditActionUseCase logAuditActionUseCase,
            AuthPort authPort,
            ObjectMapper objectMapper,
            OrderPort orderPort,
            PerfumePort perfumePort,
            ProductVariantPort variantPort,
            StorePort storePort,
            B2BQuotePort b2bQuotePort,
            EntityManager entityManager) {
        this.logAuditActionUseCase = logAuditActionUseCase;
        this.authPort = authPort;
        this.objectMapper = objectMapper;
        this.orderPort = orderPort;
        this.perfumePort = perfumePort;
        this.variantPort = variantPort;
        this.storePort = storePort;
        this.b2bQuotePort = b2bQuotePort;
        this.entityManager = entityManager;
    }

    @Autowired
    public AdminAuditAspect(
            LogAuditActionUseCase logAuditActionUseCase,
            AuthPort authPort,
            ObjectMapper objectMapper,
            ObjectProvider<OrderPort> orderPortProvider,
            ObjectProvider<PerfumePort> perfumePortProvider,
            ObjectProvider<ProductVariantPort> variantPortProvider,
            ObjectProvider<StorePort> storePortProvider,
            ObjectProvider<B2BQuotePort> b2bQuotePortProvider,
            ObjectProvider<EntityManager> entityManagerProvider) {
        this(
                logAuditActionUseCase,
                authPort,
                objectMapper,
                orderPortProvider != null ? orderPortProvider.getIfAvailable() : null,
                perfumePortProvider != null ? perfumePortProvider.getIfAvailable() : null,
                variantPortProvider != null ? variantPortProvider.getIfAvailable() : null,
                storePortProvider != null ? storePortProvider.getIfAvailable() : null,
                b2bQuotePortProvider != null ? b2bQuotePortProvider.getIfAvailable() : null,
                entityManagerProvider != null ? entityManagerProvider.getIfAvailable() : null);
    }

    @Around("@annotation(audited)")
    public Object aroundAuditedAction(ProceedingJoinPoint pjp, AuditedAdminAction audited) throws Throwable {
        String preMutationId = resolvePreMutationResourceId(pjp, audited.resource());
        String beforeState = captureBeforeState(audited.resource(), preMutationId);
        Object result = pjp.proceed();
        recordAuditLog(pjp, audited, result, beforeState);
        return result;
    }

    void recordAuditLog(JoinPoint joinPoint, AuditedAdminAction audited, Object result, String beforeState) {
        String adminId = resolveAdminId();
        if (adminId == null || adminId.isBlank()) {
            log.warn("Skipping audit log for action {} on {}: missing authenticated admin ID",
                    audited.action(), audited.resource());
            return;
        }

        try {
            String adminEmail = resolveAdminEmail(adminId);
            String resourceId = resolveResourceId(joinPoint, result, audited.resource());
            String requestSummary = serializeRequestBody(joinPoint);
            String responseSummary = serializeResponseBody(result);
            HttpServletRequest request = currentRequest();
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

    private String captureBeforeState(String resource, String resourceId) {
        if (resource == null || resource.isBlank() || resourceId == null || resourceId.isBlank()) {
            return null;
        }
        try {
            Map<String, Object> snapshot = switch (resource.trim().toLowerCase(Locale.ROOT)) {
                case "order" -> snapshotOrder(resourceId);
                case "variant" -> snapshotVariant(resourceId);
                case "perfume" -> snapshotPerfume(resourceId);
                case "user" -> snapshotUser(resourceId);
                case "store_settings" -> snapshotStore(resourceId);
                case "b2b_quote" -> snapshotB2bQuote(resourceId);
                default -> snapshotViaEntityManager(resource.trim().toLowerCase(Locale.ROOT), resourceId);
            };
            if (snapshot == null || snapshot.isEmpty()) {
                return null;
            }
            return objectMapper.writeValueAsString(snapshot);
        } catch (Exception ex) {
            log.debug("Could not capture pre-mutation state for {}:{}: {}", resource, resourceId, ex.getMessage());
            return null;
        }
    }

    private Map<String, Object> snapshotOrder(String id) {
        if (orderPort == null) {
            return null;
        }
        return orderPort.findById(new OrderId(id))
                .map(AdminAuditAspect::toOrderSnapshot)
                .orElse(null);
    }

    private static Map<String, Object> toOrderSnapshot(OrderEntity o) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", o.getId().value());
        m.put("status", o.getStatus() != null ? o.getStatus().name() : null);
        m.put("paymentMethod", o.getPaymentMethod());
        m.put("cliqSenderRef", o.getCliqSenderRef());
        m.put("carrier", o.getCarrier());
        m.put("trackingNumber", o.getTrackingNumber());
        m.put("refundedAmount", o.getRefundedAmount());
        m.put("refundReason", o.getRefundReason());
        m.put("total", o.getTotal());
        m.put("currency", o.getCurrency());
        return m;
    }

    private Map<String, Object> snapshotVariant(String id) {
        if (variantPort == null) {
            return null;
        }
        return variantPort.findById(id)
                .map(AdminAuditAspect::toVariantSnapshot)
                .orElse(null);
    }

    private static Map<String, Object> toVariantSnapshot(ProductVariantEntity v) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", v.getId());
        m.put("sku", v.getSku());
        m.put("stockQuantity", v.getStockQuantity());
        m.put("reservedQuantity", v.getReservedQuantity());
        m.put("lowStockThreshold", v.getLowStockThreshold());
        m.put("priceJod", v.getPriceJod());
        m.put("isActive", v.isActive());
        return m;
    }

    private Map<String, Object> snapshotPerfume(String id) {
        if (perfumePort == null) {
            return null;
        }
        return perfumePort.findById(new PerfumeId(id))
                .map(AdminAuditAspect::toPerfumeSnapshot)
                .orElse(null);
    }

    private static Map<String, Object> toPerfumeSnapshot(PerfumeEntity p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.getId().value());
        m.put("name", p.getName());
        m.put("price", p.getPrice());
        m.put("stockQuantity", p.getStockQuantity());
        m.put("isActive", p.isActive());
        m.put("rating", p.getRating());
        m.put("reviewCount", p.getReviewCount());
        return m;
    }

    private Map<String, Object> snapshotUser(String id) {
        if (authPort == null) {
            return null;
        }
        return authPort.findById(new AuthId(id))
                .map(AdminAuditAspect::toUserSnapshot)
                .orElse(null);
    }

    private static Map<String, Object> toUserSnapshot(AuthEntity u) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", u.getId().value());
        m.put("email", u.getEmail());
        m.put("role", u.getRole());
        m.put("name", u.getName());
        m.put("phone", u.getPhone());
        m.put("emailVerified", u.isEmailVerified());
        return m;
    }

    private Map<String, Object> snapshotStore(String id) {
        if (storePort == null) {
            return null;
        }
        return storePort.findById(new StoreId(id))
                .map(AdminAuditAspect::toStoreSnapshot)
                .orElse(null);
    }

    private static Map<String, Object> toStoreSnapshot(StoreEntity s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", s.getId().value());
        m.put("currency", s.getCurrency());
        m.put("minimumOrderQuantity", s.getMinimumOrderQuantity());
        m.put("freeShippingThreshold", s.getFreeShippingThreshold());
        m.put("cliqAlias", s.getCliqAlias());
        m.put("taxRate", s.getTaxRate());
        m.put("taxInclusive", s.isTaxInclusive());
        m.put("usdExchangeRate", s.getUsdExchangeRate());
        return m;
    }

    private Map<String, Object> snapshotB2bQuote(String id) {
        if (b2bQuotePort == null) {
            return null;
        }
        return b2bQuotePort.findById(new B2BQuoteId(id))
                .map(AdminAuditAspect::toB2bQuoteSnapshot)
                .orElse(null);
    }

    private static Map<String, Object> toB2bQuoteSnapshot(B2BQuoteEntity q) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", q.getId().value());
        m.put("companyName", q.getCompanyName());
        m.put("status", q.getStatus() != null ? q.getStatus().name() : null);
        if (q.getTerms() != null) {
            m.put("customPrice", q.getTerms().customPrice());
            m.put("minOrderQuantity", q.getTerms().minOrderQuantity());
            m.put("expirationDate", q.getTerms().expirationDate() != null
                    ? q.getTerms().expirationDate().toString() : null);
        }
        return m;
    }

    private Map<String, Object> snapshotViaEntityManager(String resource, String id) {
        if (entityManager == null) {
            return null;
        }
        String tableName = RESOURCE_TABLES.get(resource);
        if (tableName == null) {
            return null;
        }
        Class<?> entityClass = null;
        for (EntityType<?> et : entityManager.getMetamodel().getEntities()) {
            Class<?> javaType = et.getJavaType();
            Table table = javaType.getAnnotation(Table.class);
            if (table != null && tableName.equalsIgnoreCase(table.name())) {
                entityClass = javaType;
                break;
            }
        }
        if (entityClass == null) {
            return null;
        }
        Object entity = entityManager.find(entityClass, id);
        if (entity == null) {
            return null;
        }
        return extractScalarFields(entity);
    }

    private static Map<String, Object> extractScalarFields(Object entity) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        for (Class<?> cls = entity.getClass(); cls != null && cls != Object.class; cls = cls.getSuperclass()) {
            for (Field field : cls.getDeclaredFields()) {
                int mods = field.getModifiers();
                if (Modifier.isStatic(mods) || Modifier.isTransient(mods)) {
                    continue;
                }
                String name = field.getName();
                if (SENSITIVE_FIELDS.contains(name) || snapshot.containsKey(name)) {
                    continue;
                }
                try {
                    field.setAccessible(true);
                    Object value = field.get(entity);
                    if (isSimpleScalar(value)) {
                        snapshot.put(name, value instanceof Temporal ? value.toString() : value);
                    }
                } catch (Exception ignored) {
                    // skip inaccessible fields
                }
            }
        }
        return snapshot;
    }

    private static boolean isSimpleScalar(Object value) {
        if (value == null) {
            return true;
        }
        return value instanceof String
                || value instanceof Number
                || value instanceof Boolean
                || value instanceof Enum<?>
                || value instanceof BigDecimal
                || value instanceof Temporal;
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

    private String resolvePreMutationResourceId(JoinPoint joinPoint, String resource) {
        if (joinPoint.getSignature() instanceof MethodSignature sig) {
            Parameter[] params = sig.getMethod().getParameters();
            Object[] args = joinPoint.getArgs();
            for (int i = 0; i < params.length; i++) {
                PathVariable pv = params[i].getAnnotation(PathVariable.class);
                if (pv != null && args[i] != null) {
                    return String.valueOf(args[i]);
                }
            }
        }
        if ("store_settings".equalsIgnoreCase(resource)) {
            return DEFAULT_STORE_ID;
        }
        return null;
    }

    private String resolveResourceId(JoinPoint joinPoint, Object result, String resource) {
        String fromPath = resolvePreMutationResourceId(joinPoint, resource);
        if (fromPath != null) {
            return fromPath;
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
        if (!(joinPoint.getSignature() instanceof MethodSignature sig)) {
            return null;
        }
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
