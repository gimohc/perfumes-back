package com.ruml.ecommerce.core.support.function.impl;

import com.ruml.ecommerce.core.support.function.EmailSender;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import java.nio.charset.StandardCharsets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
public class SmtpEmailSender implements EmailSender {

    private static final Logger log = LoggerFactory.getLogger(SmtpEmailSender.class);
    static final String DEFAULT_FROM = "concierge@rumlparfum.jo";
    static final int DEFAULT_MAX_RETRIES = 3;
    static final long DEFAULT_INITIAL_RETRY_DELAY_MS = 500L;

    private final JavaMailSender mailSender;
    private final String fromAddress;
    private final int maxRetries;
    private final long initialRetryDelayMs;

    @Autowired
    public SmtpEmailSender(
            ObjectProvider<JavaMailSender> mailSenderProvider,
            @Value("${app.mail.from:concierge@rumlparfum.jo}") String fromAddress,
            @Value("${app.mail.max-retries:3}") int maxRetries,
            @Value("${app.mail.retry-delay-ms:500}") long initialRetryDelayMs) {
        this(resolveConfiguredMailSender(mailSenderProvider), fromAddress, maxRetries, initialRetryDelayMs);
    }

    public SmtpEmailSender(JavaMailSender mailSender, String fromAddress) {
        this(mailSender, fromAddress, DEFAULT_MAX_RETRIES, DEFAULT_INITIAL_RETRY_DELAY_MS);
    }

    public SmtpEmailSender(
            JavaMailSender mailSender,
            String fromAddress,
            int maxRetries,
            long initialRetryDelayMs) {
        this.mailSender = mailSender;
        this.fromAddress = (fromAddress == null || fromAddress.isBlank())
                ? DEFAULT_FROM
                : sanitizeHeader(fromAddress);
        this.maxRetries = Math.max(1, maxRetries);
        this.initialRetryDelayMs = Math.max(0L, initialRetryDelayMs);
    }

    @Override
    @Async("emailTaskExecutor")
    public void sendEmail(String to, String subject, String body) {
        String sanitizedTo = validateAndSanitizeRecipient(to);
        String sanitizedSubject = subject == null ? "" : sanitizeHeader(subject);
        String content = body == null ? "" : body;
        dispatchWithRetry(sanitizedTo, sanitizedSubject, null, content);
    }

    @Override
    @Async("emailTaskExecutor")
    public void sendMultipartEmail(String to, String subject, String htmlBody, String textBody) {
        String sanitizedTo = validateAndSanitizeRecipient(to);
        String sanitizedSubject = subject == null ? "" : sanitizeHeader(subject);
        String html = htmlBody == null ? "" : htmlBody;
        String text = textBody == null ? "" : textBody;
        dispatchWithRetry(sanitizedTo, sanitizedSubject, html, text);
    }

    private void dispatchWithRetry(String to, String subject, String htmlBody, String textBody) {
        if (mailSender == null) {
            log.warn("email.skipped reason=smtp_not_configured subject='{}'", subject);
            return;
        }

        long delayMs = initialRetryDelayMs;
        for (int attempt = 1; attempt <= maxRetries; attempt++) {
            try {
                MimeMessage mimeMessage = buildMimeMessage(to, subject, htmlBody, textBody);
                mailSender.send(mimeMessage);
                log.info("email.sent attempt={}/{} subject='{}' multipart={}",
                        attempt, maxRetries, subject, htmlBody != null && !htmlBody.isBlank());
                return;
            } catch (Exception ex) {
                if (attempt == maxRetries) {
                    log.error("email.failed attempts={} subject='{}' errorType={} error='{}'",
                            maxRetries, subject, ex.getClass().getSimpleName(), safeMessage(ex));
                    return;
                }
                log.warn("email.retry attempt={}/{} delayMs={} subject='{}' errorType={} error='{}'",
                        attempt, maxRetries, delayMs, subject, ex.getClass().getSimpleName(), safeMessage(ex));
                if (!sleepQuietly(delayMs)) {
                    log.warn("email.aborted reason=interrupted attempt={}/{} subject='{}'",
                            attempt, maxRetries, subject);
                    return;
                }
                delayMs = Math.min(delayMs * 2L, 30_000L);
            }
        }
    }

    private MimeMessage buildMimeMessage(String to, String subject, String htmlBody, String textBody)
            throws MessagingException {
        MimeMessage message = mailSender.createMimeMessage();
        boolean multipart = htmlBody != null && !htmlBody.isBlank();
        MimeMessageHelper helper = new MimeMessageHelper(message, multipart, StandardCharsets.UTF_8.name());
        helper.setFrom(fromAddress);
        helper.setTo(to);
        helper.setSubject(subject);
        if (multipart) {
            helper.setText(textBody, htmlBody);
        } else {
            helper.setText(textBody, false);
        }
        return message;
    }

    private static JavaMailSender resolveConfiguredMailSender(ObjectProvider<JavaMailSender> provider) {
        JavaMailSender sender = provider != null ? provider.getIfAvailable() : null;
        if (sender instanceof JavaMailSenderImpl impl
                && (impl.getHost() == null || impl.getHost().isBlank())) {
            return null;
        }
        return sender;
    }

    private static String validateAndSanitizeRecipient(String to) {
        if (to == null || to.isBlank()) {
            throw new IllegalArgumentException("Recipient email address must not be blank");
        }
        String sanitized = sanitizeHeader(to);
        if (!sanitized.contains("@") || sanitized.indexOf(' ') >= 0) {
            throw new IllegalArgumentException("Recipient email address is invalid");
        }
        return sanitized;
    }

    private static String sanitizeHeader(String value) {
        return value.replace("\r", "").replace("\n", "").trim();
    }

    private static String safeMessage(Exception ex) {
        String msg = ex.getMessage();
        if (msg == null) {
            return "";
        }
        return msg.replace("\r", " ").replace("\n", " ");
    }

    private static boolean sleepQuietly(long delayMs) {
        if (delayMs <= 0L) {
            return !Thread.currentThread().isInterrupted();
        }
        try {
            Thread.sleep(delayMs);
            return true;
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            return false;
        }
    }
}
