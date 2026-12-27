package com.ruml.ecommerce.core.order.usecase;

import com.ruml.ecommerce.core.inventory.usecase.InventoryService;
import com.ruml.ecommerce.core.order.entity.OrderEntity;
import com.ruml.ecommerce.core.order.entity.OrderStatus;
import com.ruml.ecommerce.core.order.identity.OrderId;
import com.ruml.ecommerce.core.order.port.OrderPort;
import com.ruml.ecommerce.core.shared.exception.DomainException;
import org.springframework.transaction.annotation.Transactional;

public class DefaultUpdateOrderStatusUseCase implements UpdateOrderStatusUseCase {

    private final OrderPort orderPort;
    private final InventoryService inventoryService;

    public DefaultUpdateOrderStatusUseCase(OrderPort orderPort, InventoryService inventoryService) {
        this.orderPort = orderPort;
        this.inventoryService = inventoryService;
    }

    @Override
    @Transactional
    public OrderEntity updateStatus(String orderId, OrderStatus targetStatus) {
        OrderEntity order = requireOrder(orderId);
        OrderStatus previousStatus = order.getStatus();
        order.updateStatus(targetStatus);
        orderPort.save(order);
        if (targetStatus == OrderStatus.CANCELLED && previousStatus != OrderStatus.CANCELLED) {
            inventoryService.releaseForOrder(order.getId().value(), "Order cancelled by admin");
        } else if ((targetStatus == OrderStatus.CONFIRMED && previousStatus != OrderStatus.CONFIRMED)
                || (targetStatus == OrderStatus.PAID && previousStatus != OrderStatus.PAID)) {
            inventoryService.deductReserved(order.getId().value());
        }
        return order;
    }

    @Override
    @Transactional
    public OrderEntity verifyCliq(String orderId, String actorId) {
        OrderEntity order = requireOrder(orderId);
        if (order.getStatus() != OrderStatus.AWAITING_CLIQ_VERIFICATION) {
            throw new IllegalStateException(
                    "Order must be in AWAITING_CLIQ_VERIFICATION status to verify CliQ payment (current: "
                            + order.getStatus() + ")");
        }
        order.markPaid();
        orderPort.save(order);
        inventoryService.deductReserved(order.getId().value(), actorId);
        return order;
    }

    @Override
    @Transactional
    public OrderEntity ship(String orderId, String carrier, String trackingNumber) {
        OrderEntity order = requireOrder(orderId);
        order.ship(carrier, trackingNumber);
        orderPort.save(order);
        return order;
    }

    @Override
    @Transactional
    public OrderEntity deliver(String orderId) {
        OrderEntity order = requireOrder(orderId);
        order.deliver();
        orderPort.save(order);
        return order;
    }

    private OrderEntity requireOrder(String orderId) {
        if (orderId == null || orderId.isBlank()) {
            throw new IllegalArgumentException("Order ID must not be blank");
        }
        return orderPort.findById(new OrderId(orderId))
                .orElseThrow(() -> new DomainException("ORDER_NOT_FOUND", "Order not found"));
    }
}
