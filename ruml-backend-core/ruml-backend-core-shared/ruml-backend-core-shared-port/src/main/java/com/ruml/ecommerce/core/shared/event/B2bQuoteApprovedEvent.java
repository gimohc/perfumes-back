package com.ruml.ecommerce.core.shared.event;

import java.math.BigDecimal;
import java.time.Instant;

public record B2bQuoteApprovedEvent(
        String quoteId,
        String customerEmail,
        String companyName,
        BigDecimal customPrice,
        Integer minOrderQuantity,
        Instant expirationDate,
        String locale
) implements LocalizedEmailEvent {

    @Override
    public B2bQuoteApprovedEvent withLocale(String locale) {
        return new B2bQuoteApprovedEvent(
                quoteId, customerEmail, companyName, customPrice, minOrderQuantity, expirationDate, locale);
    }
}
