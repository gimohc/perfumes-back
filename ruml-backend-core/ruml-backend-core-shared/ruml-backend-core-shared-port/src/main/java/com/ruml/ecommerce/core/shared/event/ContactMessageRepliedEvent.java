package com.ruml.ecommerce.core.shared.event;

public record ContactMessageRepliedEvent(
        String messageId,
        String senderEmail,
        String senderName,
        String originalSubject,
        String replyBody,
        String locale
) implements LocalizedEmailEvent {

    @Override
    public ContactMessageRepliedEvent withLocale(String locale) {
        return new ContactMessageRepliedEvent(
                messageId, senderEmail, senderName, originalSubject, replyBody, locale);
    }
}
