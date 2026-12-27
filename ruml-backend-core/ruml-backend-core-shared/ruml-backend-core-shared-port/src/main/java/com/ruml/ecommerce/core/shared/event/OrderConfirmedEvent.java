package com.ruml.ecommerce.core.shared.event;

import java.math.BigDecimal;
import java.util.List;

public record OrderConfirmedEvent(
        String orderId,
        String customerEmail,
        String customerName,
        String currency,
        BigDecimal subtotal,
        BigDecimal discountAmount,
        BigDecimal shippingFee,
        BigDecimal tax,
        BigDecimal total,
        String paymentMethod,
        String cliqAlias,
        String cliqReference,
        String paymentReference,
        List<OrderLineSummary> items,
        String locale
) implements LocalizedEmailEvent {

    public record OrderLineSummary(
            String label,
            int quantity,
            BigDecimal unitPrice,
            BigDecimal totalPrice
    ) {}

    public OrderConfirmedEvent {
        items = items == null ? List.of() : List.copyOf(items);
    }

    @Override
    public OrderConfirmedEvent withLocale(String locale) {
        return new OrderConfirmedEvent(
                orderId, customerEmail, customerName, currency,
                subtotal, discountAmount, shippingFee, tax, total,
                paymentMethod, cliqAlias, cliqReference, paymentReference,
                items, locale);
    }
}
