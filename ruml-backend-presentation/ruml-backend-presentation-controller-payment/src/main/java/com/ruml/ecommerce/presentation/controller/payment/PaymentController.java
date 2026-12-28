package com.ruml.ecommerce.presentation.controller.payment;

import com.ruml.ecommerce.core.order.entity.OrderEntity;
import com.ruml.ecommerce.core.order.entity.OrderItem;
import com.ruml.ecommerce.core.order.entity.OrderStatus;
import com.ruml.ecommerce.core.order.identity.OrderId;
import com.ruml.ecommerce.core.order.port.OrderPort;
import com.ruml.ecommerce.core.payment.entity.PaymentIntentEntity;
import com.ruml.ecommerce.core.payment.entity.PaymentIntentId;
import com.ruml.ecommerce.core.payment.entity.PaymentStatus;
import com.ruml.ecommerce.core.payment.port.PaymentGatewayPort;
import com.ruml.ecommerce.core.payment.port.PaymentIntentPort;
import com.ruml.ecommerce.core.shared.event.OrderConfirmedEvent;
import com.ruml.ecommerce.core.shared.event.OrderConfirmedEvent.OrderLineSummary;
import com.ruml.ecommerce.core.shared.exception.DomainException;
import com.ruml.ecommerce.core.shared.port.EventPublisherPort;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContext;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContextHolder;
import com.ruml.ecommerce.core.store.entity.StoreEntity;
import com.ruml.ecommerce.core.store.identity.StoreId;
import com.ruml.ecommerce.core.store.port.StorePort;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Initiates PCI-DSS SAQ-A compliant payment flows (Tap hosted redirect or CliQ bank transfer).
 * Never accepts raw PAN, CVV, or card expiry fields.
 */
@RestController
@Tag(name = "Payments", description = "Payment intent creation for Tap Payments hosted checkout and CliQ")
@RequestMapping("/api/payments")
public class PaymentController {

    private final OrderPort orderPort;
    private final PaymentIntentPort paymentIntentPort;
    private final PaymentGatewayPort paymentGatewayPort;
    private final EventPublisherPort eventPublisher;
    private final StorePort storePort;

    public PaymentController(
            OrderPort orderPort,
            PaymentIntentPort paymentIntentPort,
            PaymentGatewayPort paymentGatewayPort) {
        this(orderPort, paymentIntentPort, paymentGatewayPort, null, null);
    }

    @Autowired
    public PaymentController(
            OrderPort orderPort,
            PaymentIntentPort paymentIntentPort,
            PaymentGatewayPort paymentGatewayPort,
            EventPublisherPort eventPublisher,
            StorePort storePort) {
        this.orderPort = orderPort;
        this.paymentIntentPort = paymentIntentPort;
        this.paymentGatewayPort = paymentGatewayPort;
        this.eventPublisher = eventPublisher;
        this.storePort = storePort;
    }

    @PostMapping("/intents")
    @Transactional
    @Operation(summary = "Create a payment intent (Tap hosted redirect URL or CliQ verification request)")
    public ResponseEntity<CreatePaymentIntentResponse> createPaymentIntent(
            @Valid @RequestBody CreatePaymentIntentRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKeyHeader) {
        OrderEntity order = orderPort.findById(new OrderId(request.orderId().trim()))
                .orElseThrow(() -> new DomainException("ORDER_NOT_FOUND", "Order not found"));

        enforceOrderAccess(order);

        String method = request.paymentMethod().trim().toUpperCase(Locale.ROOT);
        if ("CLIQ".equals(method)) {
            if (request.cliqSenderRef() == null || request.cliqSenderRef().isBlank()) {
                throw new IllegalArgumentException("CliQ sender reference is required for CliQ payments");
            }
            order.awaitCliqVerification(request.cliqSenderRef().trim());
            orderPort.save(order);
            publishCliqInstructions(order);
            return ResponseEntity.ok(new CreatePaymentIntentResponse(
                    order.getId().value(),
                    order.getStatus().name(),
                    "CLIQ",
                    null,
                    null,
                    order.getCliqSenderRef()));
        }

        if (!"TAP".equals(method)) {
            throw new IllegalArgumentException("Unsupported payment method: " + request.paymentMethod());
        }

        if (order.getStatus() == OrderStatus.PAYMENT_FAILED) {
            order.updateStatus(OrderStatus.PENDING_PAYMENT);
        }
        if (order.getStatus() != OrderStatus.PENDING && order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            throw new IllegalStateException(
                    "Order must be PENDING or PENDING_PAYMENT to initiate Tap payment (current: "
                            + order.getStatus() + ")");
        }

        order.setPaymentMethod("TAP");
        orderPort.save(order);

        String idempotencyKey = (idempotencyKeyHeader != null && !idempotencyKeyHeader.isBlank())
                ? idempotencyKeyHeader.trim()
                : "order-" + order.getId().value() + "-tap";

        PaymentIntentEntity existing = paymentIntentPort.findByIdempotencyKey(idempotencyKey).orElse(null);
        if (existing != null && existing.getStatus() == PaymentStatus.PENDING
                && existing.getRedirectUrl() != null && !existing.getRedirectUrl().isBlank()) {
            return ResponseEntity.ok(new CreatePaymentIntentResponse(
                    order.getId().value(),
                    order.getStatus().name(),
                    "TAP",
                    existing.getId().value(),
                    existing.getRedirectUrl(),
                    null));
        }

        PaymentIntentEntity intent = new PaymentIntentEntity(
                new PaymentIntentId("pi_" + UUID.randomUUID()),
                order.getId().value(),
                order.getTotal(),
                order.getCurrency(),
                idempotencyKey);

        String redirectUrl = paymentGatewayPort.generatePaymentUrl(intent);
        intent.setRedirectUrl(redirectUrl);
        PaymentIntentEntity saved = paymentIntentPort.save(intent);

        return ResponseEntity.status(HttpStatus.CREATED).body(new CreatePaymentIntentResponse(
                order.getId().value(),
                order.getStatus().name(),
                "TAP",
                saved.getId().value(),
                saved.getRedirectUrl(),
                null));
    }

    private void publishCliqInstructions(OrderEntity order) {
        if (eventPublisher == null || order.getCustomerEmail() == null || order.getCustomerEmail().isBlank()) {
            return;
        }
        String cliqAlias = null;
        if (storePort != null) {
            cliqAlias = storePort.findById(new StoreId("store-uuid-0001"))
                    .map(StoreEntity::getCliqAlias)
                    .orElse(null);
        }
        List<OrderLineSummary> lines = order.getItems().stream()
                .map(item -> new OrderLineSummary(
                        resolveLineLabel(item),
                        item.getQuantity(),
                        item.getUnitPrice(),
                        item.getTotalPrice()))
                .toList();
        eventPublisher.publish(new OrderConfirmedEvent(
                order.getId().value(),
                order.getCustomerEmail(),
                order.getCustomerName(),
                order.getCurrency(),
                order.getSubtotal(),
                order.getDiscountAmount(),
                order.getShippingFee(),
                order.getTax(),
                order.getTotal(),
                "CLIQ",
                cliqAlias,
                order.getCliqSenderRef(),
                null,
                lines,
                null));
    }

    private static String resolveLineLabel(OrderItem item) {
        if (item.getSku() != null && !item.getSku().isBlank()) return item.getSku();
        if (item.getPerfumeId() != null && !item.getPerfumeId().isBlank()) return item.getPerfumeId();
        if (item.getVariantId() != null && !item.getVariantId().isBlank()) return item.getVariantId();
        if (item.getCarFreshenerId() != null && !item.getCarFreshenerId().isBlank()) return item.getCarFreshenerId();
        return item.getOfferId() != null ? item.getOfferId() : "Item";
    }

    private void enforceOrderAccess(OrderEntity order) {
        String customerId = order.getCustomerId();
        if (customerId != null && customerId.startsWith("guest:")) {
            return;
        }
        RequesterContext requester = RequesterContextHolder.getContext();
        if (requester == null || requester.userId() == null || requester.userId().isBlank()) {
            throw new DomainException("UNAUTHORIZED", "Authentication required to pay for this order");
        }
        boolean isOwner = customerId != null && customerId.equals(requester.userId());
        if (!isOwner && !requester.isAdmin()) {
            throw new DomainException("FORBIDDEN", "You do not have permission to pay for this order");
        }
    }

    public record CreatePaymentIntentRequest(
            @NotBlank(message = "Order ID is required")
            @Size(max = 128)
            String orderId,

            @NotBlank(message = "Payment method is required")
            @Size(max = 32)
            String paymentMethod,

            @Size(max = 255)
            String cliqSenderRef
    ) {}

    public record CreatePaymentIntentResponse(
            String orderId,
            String orderStatus,
            String paymentMethod,
            String paymentIntentId,
            String redirectUrl,
            String cliqSenderRef
    ) {}
}
