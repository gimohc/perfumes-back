package com.ruml.ecommerce.core.shared.event;

public record OrderShippedEvent(
        String orderId,
        String customerEmail,
        String customerName,
        String carrier,
        String trackingNumber,
        String locale
) implements LocalizedEmailEvent {

    @Override
    public OrderShippedEvent withLocale(String locale) {
        return new OrderShippedEvent(orderId, customerEmail, customerName, carrier, trackingNumber, locale);
    }
}
