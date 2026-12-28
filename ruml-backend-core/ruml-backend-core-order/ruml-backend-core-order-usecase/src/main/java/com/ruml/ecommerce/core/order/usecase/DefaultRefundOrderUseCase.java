package com.ruml.ecommerce.core.order.usecase;

import com.ruml.ecommerce.core.order.entity.OrderEntity;
import com.ruml.ecommerce.core.order.entity.OrderStatus;
import com.ruml.ecommerce.core.order.identity.OrderId;
import com.ruml.ecommerce.core.order.port.OrderPort;
import com.ruml.ecommerce.core.payment.entity.PaymentIntentEntity;
import com.ruml.ecommerce.core.payment.port.PaymentGatewayPort;
import com.ruml.ecommerce.core.payment.port.PaymentIntentPort;
import com.ruml.ecommerce.core.shared.event.OrderCancelledOrRefundedEvent;
import com.ruml.ecommerce.core.shared.exception.DomainException;
import com.ruml.ecommerce.core.shared.port.EventPublisherPort;
import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.transaction.annotation.Transactional;

public class DefaultRefundOrderUseCase implements RefundOrderUseCase {

    private final OrderPort orderPort;
    private final PaymentIntentPort paymentIntentPort;
    private final PaymentGatewayPort paymentGatewayPort;
    private final EventPublisherPort eventPublisher;

    public DefaultRefundOrderUseCase(
            OrderPort orderPort,
            PaymentIntentPort paymentIntentPort,
            PaymentGatewayPort paymentGatewayPort) {
        this(orderPort, paymentIntentPort, paymentGatewayPort, null);
    }

    public DefaultRefundOrderUseCase(
            OrderPort orderPort,
            PaymentIntentPort paymentIntentPort,
            PaymentGatewayPort paymentGatewayPort,
            EventPublisherPort eventPublisher) {
        this.orderPort = orderPort;
        this.paymentIntentPort = paymentIntentPort;
        this.paymentGatewayPort = paymentGatewayPort;
        this.eventPublisher = eventPublisher;
    }

    @Override
    @Transactional
    public OrderEntity refund(String orderId, BigDecimal requestedAmount, String reason) {
        if (orderId == null || orderId.isBlank()) {
            throw new IllegalArgumentException("Order ID must not be blank");
        }
        OrderEntity order = orderPort.findById(new OrderId(orderId))
                .orElseThrow(() -> new DomainException("ORDER_NOT_FOUND", "Order not found"));

        BigDecimal remaining = order.getTotal().subtract(order.getRefundedAmount());
        BigDecimal refundAmount = (requestedAmount != null) ? requestedAmount : remaining;
        if (refundAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Refund amount must be strictly positive");
        }
        if (refundAmount.compareTo(remaining) > 0) {
            throw new IllegalArgumentException(
                    "Refund amount " + refundAmount + " exceeds remaining refundable balance " + remaining);
        }

        BigDecimal newRefundedTotal = OrderEntity.roundMoney(order.getRefundedAmount().add(refundAmount));
        boolean partial = newRefundedTotal.compareTo(order.getTotal()) < 0;
        OrderStatus targetStatus = partial ? OrderStatus.PARTIALLY_REFUNDED : OrderStatus.REFUNDED;
        if (!order.canTransitionTo(targetStatus)) {
            throw new IllegalStateException(
                    "Illegal order status transition: " + order.getStatus() + " -> " + targetStatus);
        }

        String refundReference;
        boolean isCliq = "CLIQ".equalsIgnoreCase(order.getPaymentMethod());
        PaymentIntentEntity intent = paymentIntentPort
                .findFirstByOrderIdOrderByCreatedAtDesc(order.getId().value())
                .orElse(null);

        if (!isCliq && intent != null && intent.getGatewayTransactionId() != null
                && !intent.getGatewayTransactionId().isBlank()) {
            refundReference = paymentGatewayPort.createRefund(intent, refundAmount, reason);
            intent.markAsRefunded(refundReference, partial);
            paymentIntentPort.save(intent);
        } else {
            refundReference = (isCliq ? "CLIQ-MANUAL-" : "MANUAL-") + UUID.randomUUID();
            if (intent != null && (intent.getStatus() == com.ruml.ecommerce.core.payment.entity.PaymentStatus.SUCCESS
                    || intent.getStatus() == com.ruml.ecommerce.core.payment.entity.PaymentStatus.PARTIALLY_REFUNDED)) {
                intent.markAsRefunded(refundReference, partial);
                paymentIntentPort.save(intent);
            }
        }

        order.refund(refundAmount, reason, refundReference);
        orderPort.save(order);
        if (eventPublisher != null && order.getCustomerEmail() != null && !order.getCustomerEmail().isBlank()) {
            eventPublisher.publish(new OrderCancelledOrRefundedEvent(
                    order.getId().value(),
                    order.getCustomerEmail(),
                    order.getCustomerName(),
                    order.getStatus().name(),
                    order.getCurrency(),
                    refundAmount,
                    reason,
                    refundReference,
                    null));
        }
        return order;
    }
}
