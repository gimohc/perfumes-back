package com.ruml.ecommerce.core.shared.event;

public record ContactMessageReceivedEvent(
        String messageId,
        String senderEmail,
        String senderName,
        String subject,
        String locale
) implements LocalizedEmailEvent {

    @Override
    public ContactMessageReceivedEvent withLocale(String locale) {
        return new ContactMessageReceivedEvent(messageId, senderEmail, senderName, subject, locale);
    }
}
