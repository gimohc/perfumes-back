package com.ruml.ecommerce.core.order.factory.response;

import java.math.BigDecimal;
import java.util.List;

public record CheckoutQuoteResponse(
        List<QuotedLineItem> items,
        BigDecimal subtotal,
        BigDecimal discountAmount,
        BigDecimal shippingFee,
        BigDecimal freeShippingThreshold,
        BigDecimal amountRemainingForFreeShipping,
        BigDecimal taxRate,
        boolean taxInclusive,
        BigDecimal tax,
        BigDecimal total,
        String currency,
        String displayCurrency,
        BigDecimal exchangeRate,
        String region,
        BigDecimal displaySubtotal,
        BigDecimal displayDiscountAmount,
        BigDecimal displayShippingFee,
        BigDecimal displayFreeShippingThreshold,
        BigDecimal displayAmountRemainingForFreeShipping,
        BigDecimal displayTax,
        BigDecimal displayTotal,
        String promoCode
) {
    public record QuotedLineItem(
            String perfumeId,
            String variantId,
            String carFreshenerId,
            String offerId,
            String sku,
            int quantity,
            BigDecimal baseUnitPrice,
            BigDecimal unitPrice,
            BigDecimal lineTotal,
            int volumeDiscountPercent,
            BigDecimal displayUnitPrice,
            BigDecimal displayLineTotal
    ) {}
}
