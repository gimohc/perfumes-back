package com.ruml.ecommerce.core.order.usecase;

import com.ruml.ecommerce.core.order.entity.OrderEntity;
import com.ruml.ecommerce.core.order.entity.OrderStatus;

public interface UpdateOrderStatusUseCase {
    OrderEntity updateStatus(String orderId, OrderStatus targetStatus);
    OrderEntity verifyCliq(String orderId, String actorId);
    OrderEntity ship(String orderId, String carrier, String trackingNumber);
    OrderEntity deliver(String orderId);
}
