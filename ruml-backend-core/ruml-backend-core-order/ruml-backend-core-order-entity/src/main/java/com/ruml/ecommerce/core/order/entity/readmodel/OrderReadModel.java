package com.ruml.ecommerce.core.order.entity.readmodel;

import com.ruml.ecommerce.core.order.entity.OrderItem;
import com.ruml.ecommerce.core.order.entity.OrderStatus;

import java.math.BigDecimal;
import java.util.List;

public record OrderReadModel(
        String orderId,
        String customerId,
        OrderStatus status,
        List<OrderItem> items,
        BigDecimal subtotal,
        BigDecimal tax,
        BigDecimal total,
        String currency,
        BigDecimal discountAmount,
        BigDecimal shippingFee,
        String country,
        String governorate,
        String city,
        String streetAddress,
        String customerName,
        String customerEmail,
        String customerPhone,
        String carrier,
        String trackingNumber
) {
    /** Backwards-compatible constructor for callers without shipping/currency breakdown. */
    public OrderReadModel(
            String orderId,
            String customerId,
            OrderStatus status,
            List<OrderItem> items,
            BigDecimal subtotal,
            BigDecimal tax,
            BigDecimal total) {
        this(orderId, customerId, status, items, subtotal, tax, total,
                "JOD", BigDecimal.ZERO, BigDecimal.ZERO,
                null, null, null, null, null, null, null, null, null);
    }
}
