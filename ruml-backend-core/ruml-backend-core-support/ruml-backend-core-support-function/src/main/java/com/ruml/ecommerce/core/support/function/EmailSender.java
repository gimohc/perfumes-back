package com.ruml.ecommerce.core.support.function;

public interface EmailSender {
    void sendEmail(String to, String subject, String body);

    default void sendMultipartEmail(String to, String subject, String htmlBody, String textBody) {
        sendEmail(to, subject, (textBody != null && !textBody.isBlank()) ? textBody : htmlBody);
    }
}
