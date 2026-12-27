package com.ruml.ecommerce.core.order.usecase;

import com.ruml.ecommerce.core.order.entity.OrderEntity;

public interface CancelOrderUseCase {
    OrderEntity cancel(String orderId, String reason, String actorId);
}
