package com.ruml.ecommerce.core.order.entity;

public enum OrderStatus {
    PENDING,
    PENDING_PAYMENT,
    AWAITING_CLIQ_VERIFICATION,
    PAYMENT_AUTHORIZED,
    PAID,
    PAYMENT_FAILED,
    CONFIRMED,
    PROCESSING,
    SHIPPED,
    DELIVERED,
    CANCELLED,
    REFUNDED,
    PARTIALLY_REFUNDED
}
