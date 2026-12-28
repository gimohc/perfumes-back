package com.ruml.ecommerce.core.shared.event;

public record B2bQuoteReceivedEvent(
        String quoteId,
        String customerEmail,
        String companyName,
        int itemCount,
        String locale
) implements LocalizedEmailEvent {

    @Override
    public B2bQuoteReceivedEvent withLocale(String locale) {
        return new B2bQuoteReceivedEvent(quoteId, customerEmail, companyName, itemCount, locale);
    }
}
