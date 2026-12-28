package com.ruml.ecommerce.core.order.usecase;

import com.ruml.ecommerce.core.inventory.usecase.InventoryService;
import com.ruml.ecommerce.core.order.entity.OrderEntity;
import com.ruml.ecommerce.core.order.identity.OrderId;
import com.ruml.ecommerce.core.order.port.OrderPort;
import com.ruml.ecommerce.core.shared.event.OrderCancelledOrRefundedEvent;
import com.ruml.ecommerce.core.shared.exception.DomainException;
import com.ruml.ecommerce.core.shared.port.EventPublisherPort;
import org.springframework.transaction.annotation.Transactional;

public class DefaultCancelOrderUseCase implements CancelOrderUseCase {

    private final OrderPort orderPort;
    private final InventoryService inventoryService;
    private final EventPublisherPort eventPublisher;

    public DefaultCancelOrderUseCase(OrderPort orderPort, InventoryService inventoryService) {
        this(orderPort, inventoryService, null);
    }

    public DefaultCancelOrderUseCase(
            OrderPort orderPort,
            InventoryService inventoryService,
            EventPublisherPort eventPublisher) {
        this.orderPort = orderPort;
        this.inventoryService = inventoryService;
        this.eventPublisher = eventPublisher;
    }

    @Override
    @Transactional
    public OrderEntity cancel(String orderId, String reason, String actorId) {
        if (orderId == null || orderId.isBlank()) {
            throw new IllegalArgumentException("Order ID must not be blank");
        }
        OrderEntity order = orderPort.findById(new OrderId(orderId))
                .orElseThrow(() -> new DomainException("ORDER_NOT_FOUND", "Order not found"));
        order.cancel();
        orderPort.save(order);
        String releaseReason = (reason == null || reason.isBlank()) ? "ORDER_CANCELLED" : reason.trim();
        inventoryService.releaseForOrder(order.getId().value(), releaseReason, actorId);
        if (eventPublisher != null && order.getCustomerEmail() != null && !order.getCustomerEmail().isBlank()) {
            eventPublisher.publish(new OrderCancelledOrRefundedEvent(
                    order.getId().value(),
                    order.getCustomerEmail(),
                    order.getCustomerName(),
                    order.getStatus().name(),
                    order.getCurrency(),
                    order.getTotal(),
                    releaseReason,
                    null,
                    null));
        }
        return order;
    }
}
