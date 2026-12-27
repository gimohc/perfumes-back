package com.ruml.ecommerce.presentation.controller.storefront;

import com.ruml.ecommerce.core.auth.dao.jpa.AuthRepository;
import com.ruml.ecommerce.core.auth.entity.AuthEntity;
import com.ruml.ecommerce.core.auth.identity.AuthId;
import com.ruml.ecommerce.core.inventory.dao.jpa.InventoryRepository;
import com.ruml.ecommerce.core.inventory.entity.InventoryItemEntity;
import com.ruml.ecommerce.core.inventory.usecase.InventoryService;
import com.ruml.ecommerce.core.order.dao.jpa.OrderRepository;
import com.ruml.ecommerce.core.order.entity.OrderEntity;
import com.ruml.ecommerce.core.order.entity.OrderItem;
import com.ruml.ecommerce.core.order.entity.OrderStatus;
import com.ruml.ecommerce.core.order.usecase.RefundOrderUseCase;
import com.ruml.ecommerce.core.order.usecase.UpdateOrderStatusUseCase;
import com.ruml.ecommerce.core.perfume.dao.jpa.PerfumeRepository;
import com.ruml.ecommerce.core.perfume.entity.PerfumeEntity;
import com.ruml.ecommerce.core.shared.dao.pagination.PaginationMapper;
import com.ruml.ecommerce.core.shared.entity.pagination.PageQuery;
import com.ruml.ecommerce.core.shared.entity.pagination.PageResult;
import com.ruml.ecommerce.core.shared.event.ContactMessageRepliedEvent;
import com.ruml.ecommerce.core.shared.exception.DomainException;
import com.ruml.ecommerce.core.shared.port.EventPublisherPort;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContext;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContextHolder;
import com.ruml.ecommerce.core.support.dao.jpa.SupportRepository;
import com.ruml.ecommerce.core.support.entity.ContactMessageEntity;
import com.ruml.ecommerce.core.support.function.EmailSender;
import com.ruml.ecommerce.core.support.identity.SupportId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.beans.factory.annotation.Autowired;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Admin", description = "Admin operations, analytics, users, inventory & support replies API")
@RequestMapping("/api/admin")
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
public class AdminController {

    private static final Set<String> USER_SORT_FIELDS = Set.of("id", "email", "role", "createdAt");
    private static final Set<String> INVENTORY_SORT_FIELDS = Set.of("id", "perfumeId", "totalStock", "reservedStock", "createdAt");
    private static final List<String> ALLOWED_ROLES = List.of("CUSTOMER", "STAFF", "ADMIN", "SUPER_ADMIN");

    private final OrderRepository orderRepository;
    private final PerfumeRepository perfumeRepository;
    private final InventoryRepository inventoryRepository;
    private final AuthRepository authRepository;
    private final SupportRepository supportRepository;
    private final InventoryService inventoryService;
    private final EmailSender emailSender;
    private final UpdateOrderStatusUseCase updateOrderStatusUseCase;
    private final RefundOrderUseCase refundOrderUseCase;
    private final EventPublisherPort eventPublisher;

    public AdminController(
            OrderRepository orderRepository,
            PerfumeRepository perfumeRepository,
            InventoryRepository inventoryRepository,
            AuthRepository authRepository,
            SupportRepository supportRepository,
            InventoryService inventoryService,
            EmailSender emailSender) {
        this(orderRepository, perfumeRepository, inventoryRepository, authRepository,
                supportRepository, inventoryService, emailSender, null, null, null);
    }

    public AdminController(
            OrderRepository orderRepository,
            PerfumeRepository perfumeRepository,
            InventoryRepository inventoryRepository,
            AuthRepository authRepository,
            SupportRepository supportRepository,
            InventoryService inventoryService,
            EmailSender emailSender,
            UpdateOrderStatusUseCase updateOrderStatusUseCase,
            RefundOrderUseCase refundOrderUseCase) {
        this(orderRepository, perfumeRepository, inventoryRepository, authRepository,
                supportRepository, inventoryService, emailSender, updateOrderStatusUseCase, refundOrderUseCase, null);
    }

    @Autowired
    public AdminController(
            OrderRepository orderRepository,
            PerfumeRepository perfumeRepository,
            InventoryRepository inventoryRepository,
            AuthRepository authRepository,
            SupportRepository supportRepository,
            InventoryService inventoryService,
            EmailSender emailSender,
            UpdateOrderStatusUseCase updateOrderStatusUseCase,
            RefundOrderUseCase refundOrderUseCase,
            EventPublisherPort eventPublisher) {
        this.orderRepository = orderRepository;
        this.perfumeRepository = perfumeRepository;
        this.inventoryRepository = inventoryRepository;
        this.authRepository = authRepository;
        this.supportRepository = supportRepository;
        this.inventoryService = inventoryService;
        this.emailSender = emailSender;
        this.updateOrderStatusUseCase = updateOrderStatusUseCase;
        this.refundOrderUseCase = refundOrderUseCase;
        this.eventPublisher = eventPublisher;
    }

    @GetMapping("/orders")
    @Transactional(readOnly = true)
    @Operation(summary = "List and filter orders (Admin only, paginated)")
    public ResponseEntity<PageResult<AdminOrderDto>> listOrders(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDirection,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) BigDecimal minAmount,
            @RequestParam(required = false) BigDecimal maxAmount,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {

        PageQuery query = new PageQuery(page, size, sortBy, sortDirection);
        Pageable pageable = PaginationMapper.toPageable(query, PaginationMapper.ORDER_SORT_FIELDS);
        OrderStatus parsedStatus = parseOrderStatus(status);
        String normalizedSearch = (search == null || search.isBlank()) ? null : search.trim();
        Instant startInstant = parseDateStart(startDate);
        Instant endInstant = parseDateEnd(endDate);

        Page<OrderEntity> result = orderRepository.filterOrders(
                parsedStatus, normalizedSearch, minAmount, maxAmount, startInstant, endInstant, pageable);
        return ResponseEntity.ok(PaginationMapper.toPageResult(result, AdminOrderDto::from));
    }

    @PatchMapping("/orders/{id}/status")
    @Transactional
    @Operation(summary = "Update order status (Admin only)")
    public ResponseEntity<AdminOrderDto> updateOrderStatus(
            @PathVariable String id,
            @Valid @RequestBody UpdateOrderStatusRequest request) {
        OrderEntity saved = updateOrderStatusUseCase.updateStatus(id, request.status());
        return ResponseEntity.ok(AdminOrderDto.from(saved));
    }

    @PostMapping("/orders/{id}/verify-cliq")
    @Transactional
    @Operation(summary = "Verify CliQ bank transfer and transition order to PAID (Admin only)")
    public ResponseEntity<AdminOrderDto> verifyCliq(@PathVariable String id) {
        RequesterContext ctx = RequesterContextHolder.getContext();
        String actorId = (ctx != null && ctx.userId() != null) ? ctx.userId() : "admin";
        OrderEntity saved = updateOrderStatusUseCase.verifyCliq(id, actorId);
        return ResponseEntity.ok(AdminOrderDto.from(saved));
    }

    @PostMapping("/orders/{id}/process")
    @Transactional
    @Operation(summary = "Mark a paid order as PROCESSING (Admin only)")
    public ResponseEntity<AdminOrderDto> startProcessing(@PathVariable String id) {
        OrderEntity saved = updateOrderStatusUseCase.updateStatus(id, OrderStatus.PROCESSING);
        return ResponseEntity.ok(AdminOrderDto.from(saved));
    }

    @PostMapping("/orders/{id}/ship")
    @Transactional
    @Operation(summary = "Ship an order with required carrier and tracking number (Admin only)")
    public ResponseEntity<AdminOrderDto> shipOrder(
            @PathVariable String id,
            @Valid @RequestBody ShipOrderRequest request) {
        OrderEntity saved = updateOrderStatusUseCase.ship(id, request.carrier(), request.trackingNumber());
        return ResponseEntity.ok(AdminOrderDto.from(saved));
    }

    @PostMapping("/orders/{id}/deliver")
    @Transactional
    @Operation(summary = "Mark a shipped order as DELIVERED (Admin only)")
    public ResponseEntity<AdminOrderDto> deliverOrder(@PathVariable String id) {
        OrderEntity saved = updateOrderStatusUseCase.deliver(id);
        return ResponseEntity.ok(AdminOrderDto.from(saved));
    }

    @PostMapping("/orders/{id}/refund")
    @Transactional
    @Operation(summary = "Refund an order via Tap Refunds API or manual CliQ refund (Admin only)")
    public ResponseEntity<AdminOrderDto> refundOrder(
            @PathVariable String id,
            @Valid @RequestBody(required = false) RefundOrderRequest request) {
        BigDecimal amount = request != null ? request.amount() : null;
        String reason = request != null ? request.reason() : null;
        OrderEntity saved = refundOrderUseCase.refund(id, amount, reason);
        return ResponseEntity.ok(AdminOrderDto.from(saved));
    }

    private static boolean isExcludedFromRevenue(OrderStatus status) {
        return status == OrderStatus.CANCELLED
                || status == OrderStatus.PAYMENT_FAILED
                || status == OrderStatus.REFUNDED;
    }

    @GetMapping("/metrics")
    @Transactional(readOnly = true)
    @Operation(summary = "Get admin dashboard KPI metrics")
    public ResponseEntity<List<MetricDto>> getMetrics() {
        List<OrderEntity> orders = orderRepository.findAll();
        BigDecimal totalRevenue = orders.stream()
                .filter(o -> !isExcludedFromRevenue(o.getStatus()))
                .map(o -> o.getTotal().subtract(o.getRefundedAmount()).max(BigDecimal.ZERO))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        long activeOrders = orders.stream()
                .filter(o -> o.getStatus() != OrderStatus.DELIVERED && !isExcludedFromRevenue(o.getStatus()))
                .count();
        long customerCount = authRepository.count();
        BigDecimal avgOrderValue = orders.isEmpty()
                ? BigDecimal.ZERO
                : totalRevenue.divide(BigDecimal.valueOf(orders.size()), 2, RoundingMode.HALF_UP);

        return ResponseEntity.ok(List.of(
                new MetricDto("Total Revenue", "JOD " + totalRevenue.setScale(2, RoundingMode.HALF_UP), "+0.0%", true),
                new MetricDto("Active Orders", String.valueOf(activeOrders), "+0.0%", true),
                new MetricDto("Customers", String.valueOf(customerCount), "+0.0%", true),
                new MetricDto("Avg Order Value", "JOD " + avgOrderValue, "+0.0%", true)
        ));
    }

    @GetMapping("/revenue")
    @Transactional(readOnly = true)
    @Operation(summary = "Get revenue time-series grouped by 7days, 30days, and 1year")
    public ResponseEntity<Map<String, List<RevenuePointDto>>> getRevenue() {
        List<OrderEntity> validOrders = orderRepository.findAll().stream()
                .filter(o -> !isExcludedFromRevenue(o.getStatus()))
                .toList();
        LocalDate today = LocalDate.now(ZoneOffset.UTC);

        List<RevenuePointDto> sevenDays = buildDailySeries(validOrders, today, 7);
        List<RevenuePointDto> thirtyDays = buildDailySeries(validOrders, today, 30);
        List<RevenuePointDto> oneYear = buildMonthlySeries(validOrders, today);

        Map<String, List<RevenuePointDto>> payload = new LinkedHashMap<>();
        payload.put("7days", sevenDays);
        payload.put("30days", thirtyDays);
        payload.put("1year", oneYear);
        return ResponseEntity.ok(payload);
    }

    @GetMapping("/top-products")
    @Transactional(readOnly = true)
    @Operation(summary = "Get top selling products")
    public ResponseEntity<List<TopProductDto>> getTopProducts() {
        Map<String, Long> salesByPerfume = new HashMap<>();
        Map<String, BigDecimal> revenueByPerfume = new HashMap<>();
        for (OrderEntity order : orderRepository.findAll()) {
            if (isExcludedFromRevenue(order.getStatus()) || order.getItems() == null) {
                continue;
            }
            for (OrderItem item : order.getItems()) {
                String key = item.getPerfumeId() != null ? item.getPerfumeId()
                        : item.getVariantId() != null ? item.getVariantId()
                        : item.getCarFreshenerId() != null ? item.getCarFreshenerId()
                        : item.getOfferId();
                if (key == null) {
                    continue;
                }
                salesByPerfume.merge(key, (long) item.getQuantity(), Long::sum);
                revenueByPerfume.merge(key, item.getTotalPrice(), BigDecimal::add);
            }
        }
        Map<String, String> nameById = perfumeRepository.findAll().stream()
                .collect(Collectors.toMap(p -> p.getId().value(), PerfumeEntity::getName, (a, b) -> a));

        List<TopProductDto> top = salesByPerfume.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue(Comparator.reverseOrder()))
                .limit(10)
                .map(e -> new TopProductDto(
                        e.getKey(),
                        nameById.getOrDefault(e.getKey(), e.getKey()),
                        e.getValue(),
                        revenueByPerfume.getOrDefault(e.getKey(), BigDecimal.ZERO),
                        "+0%"))
                .toList();
        return ResponseEntity.ok(top);
    }

    @GetMapping("/inventory")
    @Transactional(readOnly = true)
    @Operation(summary = "List inventory items (paginated)")
    public ResponseEntity<PageResult<InventoryDto>> getInventory(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDirection) {
        PageQuery query = new PageQuery(page, size, sortBy, sortDirection);
        Pageable pageable = PaginationMapper.toPageable(query, INVENTORY_SORT_FIELDS);
        Page<InventoryItemEntity> result = inventoryRepository.findAll(pageable);
        return ResponseEntity.ok(PaginationMapper.toPageResult(result, InventoryDto::from));
    }

    @GetMapping("/users")
    @Transactional(readOnly = true)
    @Operation(summary = "List users (paginated)")
    public ResponseEntity<PageResult<AdminUserDto>> listUsers(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDirection) {
        PageQuery query = new PageQuery(page, size, sortBy, sortDirection);
        Pageable pageable = PaginationMapper.toPageable(query, USER_SORT_FIELDS);
        Page<AuthEntity> result = authRepository.findAll(pageable);
        return ResponseEntity.ok(PaginationMapper.toPageResult(result, AdminUserDto::from));
    }

    @PatchMapping("/users/{id}/role")
    @Transactional
    @Operation(summary = "Update user role (Super Admin / Admin)")
    public ResponseEntity<AdminUserDto> updateUserRole(
            @PathVariable String id,
            @Valid @RequestBody UpdateRoleRequest request) {
        String normalizedRole = request.role().trim().toUpperCase(Locale.ROOT);
        if (!ALLOWED_ROLES.contains(normalizedRole)) {
            throw new DomainException("INVALID_ROLE", "Unsupported role: " + request.role());
        }
        AuthEntity user = authRepository.findById(new AuthId(id))
                .orElseThrow(() -> new DomainException("USER_NOT_FOUND", "User not found"));
        user.updateRole(normalizedRole);
        return ResponseEntity.ok(AdminUserDto.from(authRepository.save(user)));
    }

    @GetMapping("/roles")
    @Operation(summary = "List available RBAC roles")
    public ResponseEntity<List<RoleDto>> listRoles() {
        return ResponseEntity.ok(List.of(
                new RoleDto("CUSTOMER", "Customer", "Standard storefront buyer account"),
                new RoleDto("STAFF", "Staff", "Order fulfillment and catalog support"),
                new RoleDto("ADMIN", "Admin", "Store management, catalog, orders, and analytics"),
                new RoleDto("SUPER_ADMIN", "Super Admin", "Full system administration and role management")
        ));
    }

    @PostMapping("/messages/{id}/reply")
    @Transactional
    @Operation(summary = "Record an admin reply to a contact message")
    public ResponseEntity<MessageReplyDto> replyToMessage(
            @PathVariable String id,
            @Valid @RequestBody MessageReplyRequest request) {
        ContactMessageEntity message = supportRepository.findById(new SupportId(id))
                .orElseThrow(() -> new DomainException("MESSAGE_NOT_FOUND", "Contact message not found"));
        message.reply(request.replyBody());
        ContactMessageEntity saved = supportRepository.save(message);
        if (eventPublisher != null) {
            eventPublisher.publish(new ContactMessageRepliedEvent(
                    saved.getId().value(),
                    saved.getSenderEmail(),
                    saved.getName(),
                    saved.getSubject(),
                    request.replyBody(),
                    null));
        } else if (emailSender != null) {
            emailSender.sendEmail(
                    saved.getSenderEmail(),
                    "Reply to your Ruml Parfum inquiry",
                    request.replyBody());
        }
        return ResponseEntity.ok(new MessageReplyDto(
                saved.getId().value(), saved.getSenderEmail(), saved.isReplied(),
                saved.getReplyBody(), saved.getRepliedAt()));
    }

    private static List<RevenuePointDto> buildDailySeries(List<OrderEntity> orders, LocalDate today, int days) {
        DateTimeFormatter fmt = DateTimeFormatter.ISO_LOCAL_DATE;
        Map<LocalDate, BigDecimal> totals = new HashMap<>();
        for (OrderEntity o : orders) {
            if (o.getCreatedAt() != null) {
                LocalDate d = o.getCreatedAt().atZone(ZoneOffset.UTC).toLocalDate();
                totals.merge(d, o.getTotal(), BigDecimal::add);
            }
        }
        List<RevenuePointDto> points = new java.util.ArrayList<>();
        for (int i = days - 1; i >= 0; i--) {
            LocalDate d = today.minusDays(i);
            points.add(new RevenuePointDto(d.format(fmt), totals.getOrDefault(d, BigDecimal.ZERO)));
        }
        return points;
    }

    private static List<RevenuePointDto> buildMonthlySeries(List<OrderEntity> orders, LocalDate today) {
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("MMM");
        Map<String, BigDecimal> totals = new HashMap<>();
        for (OrderEntity o : orders) {
            if (o.getCreatedAt() != null) {
                LocalDate d = o.getCreatedAt().atZone(ZoneOffset.UTC).toLocalDate();
                String key = d.getYear() + "-" + d.getMonthValue();
                totals.merge(key, o.getTotal(), BigDecimal::add);
            }
        }
        List<RevenuePointDto> points = new java.util.ArrayList<>();
        for (int i = 11; i >= 0; i--) {
            LocalDate m = today.minusMonths(i);
            String key = m.getYear() + "-" + m.getMonthValue();
            points.add(new RevenuePointDto(m.format(fmt), totals.getOrDefault(key, BigDecimal.ZERO)));
        }
        return points;
    }

    private static OrderStatus parseOrderStatus(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return OrderStatus.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new DomainException("INVALID_STATUS", "Unsupported order status: " + raw);
        }
    }

    private static Instant parseDateStart(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return LocalDate.parse(raw.trim()).atStartOfDay(ZoneOffset.UTC).toInstant();
    }

    private static Instant parseDateEnd(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return LocalDate.parse(raw.trim()).plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().minusMillis(1);
    }

    public record AdminOrderDto(
            String orderId, String customerId, OrderStatus status, List<OrderItem> items,
            BigDecimal subtotal, BigDecimal tax, BigDecimal total, Instant createdAt, Instant updatedAt,
            String carrier, String trackingNumber, String paymentMethod, String cliqSenderRef,
            BigDecimal refundedAmount, String refundReason, String refundReference
    ) {
        static AdminOrderDto from(OrderEntity o) {
            return new AdminOrderDto(o.getId().value(), o.getCustomerId(), o.getStatus(),
                    o.getItems(), o.getSubtotal(), o.getTax(), o.getTotal(),
                    o.getCreatedAt(), o.getUpdatedAt(),
                    o.getCarrier(), o.getTrackingNumber(), o.getPaymentMethod(), o.getCliqSenderRef(),
                    o.getRefundedAmount(), o.getRefundReason(), o.getRefundReference());
        }
    }

    public record UpdateOrderStatusRequest(@NotNull OrderStatus status) {}

    public record ShipOrderRequest(
            @NotBlank(message = "Carrier is required") @Size(max = 100) String carrier,
            @NotBlank(message = "Tracking number is required") @Size(max = 128) String trackingNumber
    ) {}

    public record RefundOrderRequest(
            @DecimalMin(value = "0.01", message = "Refund amount must be greater than zero") BigDecimal amount,
            @Size(max = 500) String reason
    ) {}

    public record MetricDto(String title, String value, String trend, boolean isPositive) {}

    public record RevenuePointDto(String name, BigDecimal revenue) {}

    public record TopProductDto(String id, String name, long sales, BigDecimal revenue, String trend) {}

    public record InventoryDto(String id, String perfumeId, int totalStock, int reservedStock, int availableStock) {
        static InventoryDto from(InventoryItemEntity e) {
            return new InventoryDto(e.getId().value(), e.getPerfumeId(), e.getTotalStock(),
                    e.getReservedStock(), e.getAvailableStock());
        }
    }

    public record AdminUserDto(String id, String email, String name, String phone, String role,
                               boolean emailVerified, Instant createdAt) {
        static AdminUserDto from(AuthEntity e) {
            return new AdminUserDto(e.getId().value(), e.getEmail(), e.getName(), e.getPhone(),
                    e.getRole(), e.isEmailVerified(), e.getCreatedAt());
        }
    }

    public record UpdateRoleRequest(@NotBlank @Size(max = 50) String role) {}

    public record RoleDto(String id, String name, String description) {}

    public record MessageReplyRequest(@NotBlank @Size(max = 5000) String replyBody) {}

    public record MessageReplyDto(String id, String senderEmail, boolean replied, String replyBody, Instant repliedAt) {}
}
