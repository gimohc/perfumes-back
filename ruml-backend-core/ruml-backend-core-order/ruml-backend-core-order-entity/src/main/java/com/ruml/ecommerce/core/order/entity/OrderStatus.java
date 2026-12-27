package com.ruml.ecommerce.core.order.entity;

public enum OrderStatus {
    PENDING,
    PENDING_PAYMENT,
    PAYMENT_AUTHORIZED,
    CONFIRMED,
    SHIPPED,
    DELIVERED,
    CANCELLED
}
