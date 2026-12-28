package com.ruml.ecommerce.presentation.controller.payment;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ruml.ecommerce.core.inventory.usecase.InventoryService;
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
import com.ruml.ecommerce.core.shared.port.EventPublisherPort;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.Collections;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Payment Webhook", description = "Payment provider webhook receiver")
@RequestMapping("/api/payments/webhook")
public class PaymentWebhookController {

    public static final String HASHSTRING_HEADER = "hashstring";
    private static final int MAX_TRACKED_EVENTS = 10_000;
    private static final Set<String> SUCCESS_STATUSES = Set.of(
            "CAPTURED", "PAID", "SUCCESS");
    private static final Set<String> FAILURE_STATUSES = Set.of(
            "FAILED", "DECLINED", "CANCELLED", "ABANDONED", "VOID", "RESTRICTED", "TIMEDOUT");
    private static final Set<OrderStatus> PAYABLE_ORDER_STATUSES = Set.of(
            OrderStatus.PENDING_PAYMENT, OrderStatus.PENDING, OrderStatus.PAYMENT_AUTHORIZED,
            OrderStatus.AWAITING_CLIQ_VERIFICATION);
    private static final Set<OrderStatus> FAILABLE_ORDER_STATUSES = Set.of(
            OrderStatus.PENDING_PAYMENT, OrderStatus.PENDING, OrderStatus.PAYMENT_AUTHORIZED);
    private static final Logger log = LoggerFactory.getLogger(PaymentWebhookController.class);
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper()
            .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION);

    private final PaymentGatewayPort paymentGatewayPort;
    private final PaymentIntentPort paymentIntentPort;
    private final OrderPort orderPort;
    private final InventoryService inventoryService;
    private final TransactionTemplate transactionTemplate;
    private final EventPublisherPort eventPublisher;
    private final Set<String> processedEventKeys = Collections.synchronizedSet(
            Collections.newSetFromMap(new LinkedHashMap<>(128, 0.75f, false) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, Boolean> eldest) {
                    return size() > MAX_TRACKED_EVENTS;
                }
            }));

    public PaymentWebhookController(
            PaymentGatewayPort paymentGatewayPort,
            PaymentIntentPort paymentIntentPort,
            OrderPort orderPort,
            InventoryService inventoryService,
            TransactionTemplate transactionTemplate) {
        this(paymentGatewayPort, paymentIntentPort, orderPort, inventoryService, transactionTemplate, null);
    }

    @Autowired
    public PaymentWebhookController(
            PaymentGatewayPort paymentGatewayPort,
            PaymentIntentPort paymentIntentPort,
            OrderPort orderPort,
            InventoryService inventoryService,
            TransactionTemplate transactionTemplate,
            EventPublisherPort eventPublisher) {
        this.paymentGatewayPort = paymentGatewayPort;
        this.paymentIntentPort = paymentIntentPort;
        this.orderPort = orderPort;
        this.inventoryService = inventoryService;
        this.transactionTemplate = transactionTemplate;
        this.eventPublisher = eventPublisher;
    }

    @PostMapping("/tap")
    @Operation(summary = "Receive and verify Tap Payments webhook events")
    public ResponseEntity<Map<String, Object>> handleTapWebhook(
            @RequestBody(required = false) String rawPayload,
            @RequestHeader(value = HASHSTRING_HEADER, required = false) String signature) {
        if (rawPayload == null || rawPayload.isBlank()
                || signature == null || signature.isBlank()
                || !paymentGatewayPort.verifyWebhookSignature(rawPayload, signature)) {
            log.warn("Rejected Tap webhook request due to missing or invalid signature");
            return problemResponse(
                    HttpStatus.UNAUTHORIZED,
                    "invalid-webhook-signature",
                    "Unauthorized",
                    "Invalid or missing Tap webhook signature.");
        }

        JsonNode root;
        try {
            root = OBJECT_MAPPER.readTree(rawPayload);
        } catch (JsonProcessingException e) {
            return problemResponse(
                    HttpStatus.BAD_REQUEST,
                    "invalid-webhook-payload",
                    "Bad Request",
                    "Webhook payload is not valid JSON.");
        }

        if (root == null || !root.isObject()) {
            return problemResponse(
                    HttpStatus.BAD_REQUEST,
                    "invalid-webhook-payload",
                    "Bad Request",
                    "Webhook payload must be a JSON object.");
        }

        String chargeId = textOrNull(root, "id");
        String paymentIntentId = textOrNull(root.path("metadata"), "paymentIntentId");
        if (paymentIntentId == null) {
            paymentIntentId = textOrNull(root.path("reference"), "payment");
        }
        String orderId = textOrNull(root.path("metadata"), "orderId");
        if (orderId == null) {
            orderId = textOrNull(root.path("reference"), "order");
        }
        String status = textOrNull(root, "status");
        String normalizedStatus = status != null ? status.trim().toUpperCase(Locale.ROOT) : null;

        String idempotencyKey = resolveIdempotencyKey(chargeId, paymentIntentId, orderId, normalizedStatus);
        if (idempotencyKey == null) {
            return problemResponse(
                    HttpStatus.BAD_REQUEST,
                    "missing-webhook-identifier",
                    "Bad Request",
                    "Webhook payload must contain charge id, paymentIntentId, or orderId.");
        }

        boolean isDuplicate = processedEventKeys.contains(idempotencyKey);
        if (!isDuplicate && normalizedStatus != null) {
            if (SUCCESS_STATUSES.contains(normalizedStatus)) {
                handlePaymentSuccess(chargeId, paymentIntentId, orderId, normalizedStatus);
            } else if (FAILURE_STATUSES.contains(normalizedStatus)) {
                handlePaymentFailure(chargeId, paymentIntentId, orderId, normalizedStatus);
            }
        }

        boolean newlyRecorded = processedEventKeys.add(idempotencyKey);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("received", true);
        body.put("duplicate", !newlyRecorded);
        if (chargeId != null) {
            body.put("chargeId", chargeId);
        }
        if (paymentIntentId != null) {
            body.put("paymentIntentId", paymentIntentId);
        }
        if (orderId != null) {
            body.put("orderId", orderId);
        }
        if (status != null) {
            body.put("status", status);
        }

        if (!newlyRecorded) {
            log.info("Ignoring duplicate Tap webhook event for key={}", idempotencyKey);
        } else {
            log.info("Accepted verified Tap webhook event chargeId={} paymentIntentId={} orderId={} status={}",
                    chargeId, paymentIntentId, orderId, status);
        }

        return ResponseEntity.ok(body);
    }

    private void handlePaymentSuccess(
            String chargeId, String paymentIntentId, String orderId, String normalizedStatus) {
        transactionTemplate.executeWithoutResult(txStatus -> {
            String resolvedOrderId = orderId;
            if (paymentIntentId != null) {
                PaymentIntentEntity intent = paymentIntentPort.findById(new PaymentIntentId(paymentIntentId))
                        .orElse(null);
                if (intent != null) {
                    if (intent.getStatus() == PaymentStatus.SUCCESS
                            || intent.getStatus() == PaymentStatus.REFUNDED
                            || intent.getStatus() == PaymentStatus.PARTIALLY_REFUNDED) {
                        log.info("Ignoring duplicate {} webhook for already succeeded paymentIntentId={} chargeId={}",
                                normalizedStatus, paymentIntentId, chargeId);
                        resolvedOrderId = intent.getOrderId();
                    } else {
                        intent.markAsSuccess(chargeId);
                        paymentIntentPort.save(intent);
                        resolvedOrderId = intent.getOrderId();
                    }
                } else {
                    log.warn("PaymentIntent not found for Tap success webhook paymentIntentId={} chargeId={}",
                            paymentIntentId, chargeId);
                }
            }

            if (resolvedOrderId == null) {
                log.warn("No orderId resolved for Tap success webhook paymentIntentId={} chargeId={}",
                        paymentIntentId, chargeId);
                return;
            }

            OrderEntity order = orderPort.findById(new OrderId(resolvedOrderId)).orElse(null);
            if (order == null) {
                log.warn("Order not found for Tap success webhook orderId={} chargeId={}",
                        resolvedOrderId, chargeId);
                return;
            }

            if (!PAYABLE_ORDER_STATUSES.contains(order.getStatus())) {
                log.info("Skipping markPaid for orderId={} in status={} on {} webhook",
                        resolvedOrderId, order.getStatus(), normalizedStatus);
                return;
            }

            order.markPaid();
            orderPort.save(order);
            inventoryService.deductReserved(
                    order.getId().value(),
                    "payment-webhook:tap");
            publishTapReceipt(order, chargeId);
        });
    }

    private void publishTapReceipt(OrderEntity order, String chargeId) {
        if (eventPublisher == null || order.getCustomerEmail() == null || order.getCustomerEmail().isBlank()) {
            return;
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
                "TAP",
                null,
                null,
                chargeId,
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

    private void handlePaymentFailure(
            String chargeId, String paymentIntentId, String orderId, String normalizedStatus) {
        transactionTemplate.executeWithoutResult(txStatus -> {
            String resolvedOrderId = orderId;
            if (paymentIntentId != null) {
                PaymentIntentEntity intent = paymentIntentPort.findById(new PaymentIntentId(paymentIntentId))
                        .orElse(null);
                if (intent != null) {
                    if (intent.getStatus() == PaymentStatus.SUCCESS
                            || intent.getStatus() == PaymentStatus.REFUNDED
                            || intent.getStatus() == PaymentStatus.PARTIALLY_REFUNDED) {
                        log.warn("Ignoring {} webhook for already succeeded paymentIntentId={} chargeId={}",
                                normalizedStatus, paymentIntentId, chargeId);
                        return;
                    }
                    if ("TIMEDOUT".equals(normalizedStatus)) {
                        intent.markAsExpired();
                    } else {
                        intent.markAsFailed(chargeId);
                    }
                    paymentIntentPort.save(intent);
                    resolvedOrderId = intent.getOrderId();
                } else {
                    log.warn("PaymentIntent not found for Tap failure webhook paymentIntentId={} chargeId={}",
                            paymentIntentId, chargeId);
                }
            }

            if (resolvedOrderId == null) {
                log.warn("No orderId resolved for Tap failure webhook paymentIntentId={} chargeId={}",
                        paymentIntentId, chargeId);
                return;
            }

            OrderEntity order = orderPort.findById(new OrderId(resolvedOrderId)).orElse(null);
            if (order == null) {
                log.warn("Order not found for Tap failure webhook orderId={} chargeId={}",
                        resolvedOrderId, chargeId);
                return;
            }

            if (!FAILABLE_ORDER_STATUSES.contains(order.getStatus())) {
                log.info("Skipping payment failure/release for orderId={} in status={} on {} webhook",
                        resolvedOrderId, order.getStatus(), normalizedStatus);
                return;
            }

            order.markPaymentFailed();
            orderPort.save(order);
            inventoryService.releaseForOrder(
                    order.getId().value(),
                    "PAYMENT_" + normalizedStatus,
                    "payment-webhook:tap");
        });
    }

    private String resolveIdempotencyKey(
            String chargeId, String paymentIntentId, String orderId, String normalizedStatus) {
        String baseKey;
        if (chargeId != null) {
            baseKey = "charge:" + chargeId;
        } else if (paymentIntentId != null) {
            baseKey = "intent:" + paymentIntentId;
        } else if (orderId != null) {
            baseKey = "order:" + orderId;
        } else {
            return null;
        }
        return normalizedStatus != null ? baseKey + ":" + normalizedStatus : baseKey;
    }

    private ResponseEntity<Map<String, Object>> problemResponse(
            HttpStatus status, String errorCode, String title, String detail) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("type", "https://api.rumlscents.com/errors/" + errorCode);
        body.put("title", title);
        body.put("status", status.value());
        body.put("detail", detail);
        body.put("instance", "/api/payments/webhook/tap");
        return ResponseEntity.status(status)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(body);
    }

    private static String textOrNull(JsonNode parent, String field) {
        if (parent == null || parent.isMissingNode() || parent.isNull()) {
            return null;
        }
        JsonNode value = parent.get(field);
        if (value == null || value.isNull() || value.isContainerNode()) {
            return null;
        }
        String text = value.asText();
        return text.isBlank() ? null : text;
    }
}
