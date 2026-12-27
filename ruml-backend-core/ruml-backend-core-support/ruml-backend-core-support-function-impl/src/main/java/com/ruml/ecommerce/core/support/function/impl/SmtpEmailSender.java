package com.ruml.ecommerce.core.support.function.impl;

import com.ruml.ecommerce.core.support.function.EmailSender;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

public class SmtpEmailSender implements EmailSender {

    private static final Logger log = LoggerFactory.getLogger(SmtpEmailSender.class);

    private final JavaMailSender mailSender;
    private final String fromAddress;

    public SmtpEmailSender(JavaMailSender mailSender, String fromAddress) {
        this.mailSender = mailSender;
        this.fromAddress = (fromAddress == null || fromAddress.isBlank())
                ? "concierge@rumlparfum.jo"
                : sanitizeHeader(fromAddress);
    }

    @Override
    public void sendEmail(String to, String subject, String body) {
        if (to == null || to.isBlank()) {
            throw new IllegalArgumentException("Recipient email address must not be blank");
        }
        String sanitizedTo = sanitizeHeader(to);
        if (!sanitizedTo.contains("@") || sanitizedTo.indexOf(' ') >= 0) {
            throw new IllegalArgumentException("Recipient email address is invalid");
        }
        String sanitizedSubject = subject == null ? "" : sanitizeHeader(subject);
        String content = body == null ? "" : body;

        if (mailSender == null) {
            log.warn("SMTP host is not configured; skipping email delivery for subject='{}'", sanitizedSubject);
            return;
        }

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromAddress);
        message.setTo(sanitizedTo);
        message.setSubject(sanitizedSubject);
        message.setText(content);
        mailSender.send(message);
        log.info("Dispatched email via SMTP for subject='{}'", sanitizedSubject);
    }

    private static String sanitizeHeader(String value) {
        return value.replace("\r", "").replace("\n", "").trim();
    }
}
