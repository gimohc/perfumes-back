package com.ruml.ecommerce.core.support.entity.readmodel;

import java.time.Instant;

public record ContactMessageReadModel(
    String id,
    String senderEmail,
    String subject,
    String messageBody,
    boolean replied,
    String name,
    String phone,
    String replyBody,
    Instant repliedAt,
    Instant createdAt
) {
    public ContactMessageReadModel(String id, String senderEmail, String subject, String messageBody, boolean replied) {
        this(id, senderEmail, subject, messageBody, replied, null, null, null, null, null);
    }
}
