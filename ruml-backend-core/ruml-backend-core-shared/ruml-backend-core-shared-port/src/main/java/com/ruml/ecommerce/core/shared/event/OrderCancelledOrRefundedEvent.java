package com.ruml.ecommerce.core.shared.event;

import java.math.BigDecimal;

public record OrderCancelledOrRefundedEvent(
        String orderId,
        String customerEmail,
        String customerName,
        String eventType,
        String currency,
        BigDecimal amount,
        String reason,
        String refundReference,
        String locale
) implements LocalizedEmailEvent {

    @Override
    public OrderCancelledOrRefundedEvent withLocale(String locale) {
        return new OrderCancelledOrRefundedEvent(
                orderId, customerEmail, customerName, eventType,
                currency, amount, reason, refundReference, locale);
    }
}
