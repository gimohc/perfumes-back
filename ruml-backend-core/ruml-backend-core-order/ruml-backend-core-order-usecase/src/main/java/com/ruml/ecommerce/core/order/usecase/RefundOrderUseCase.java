package com.ruml.ecommerce.core.order.usecase;

import com.ruml.ecommerce.core.order.entity.OrderEntity;
import java.math.BigDecimal;

public interface RefundOrderUseCase {
    OrderEntity refund(String orderId, BigDecimal amount, String reason);
}
