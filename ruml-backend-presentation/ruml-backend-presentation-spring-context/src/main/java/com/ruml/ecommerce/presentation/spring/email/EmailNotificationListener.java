package com.ruml.ecommerce.presentation.spring.email;

import com.ruml.ecommerce.core.shared.event.B2bQuoteApprovedEvent;
import com.ruml.ecommerce.core.shared.event.B2bQuoteReceivedEvent;
import com.ruml.ecommerce.core.shared.event.ContactMessageReceivedEvent;
import com.ruml.ecommerce.core.shared.event.ContactMessageRepliedEvent;
import com.ruml.ecommerce.core.shared.event.EmailVerificationRequestedEvent;
import com.ruml.ecommerce.core.shared.event.OrderCancelledOrRefundedEvent;
import com.ruml.ecommerce.core.shared.event.OrderConfirmedEvent;
import com.ruml.ecommerce.core.shared.event.OrderShippedEvent;
import com.ruml.ecommerce.core.shared.event.PasswordResetRequestedEvent;
import com.ruml.ecommerce.core.support.function.EmailSender;
import com.ruml.ecommerce.core.support.function.impl.EmailTemplateService;
import com.ruml.ecommerce.core.support.function.impl.EmailTemplateService.RenderedEmail;
import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class EmailNotificationListener {

    private static final Logger log = LoggerFactory.getLogger(EmailNotificationListener.class);

    private final EmailSender emailSender;
    private final EmailTemplateService templateService;
    private final String frontendBaseUrl;
    private final String defaultCliqAlias;

    public EmailNotificationListener(
            EmailSender emailSender,
            EmailTemplateService templateService,
            @Value("${app.mail.frontend-base-url:http://localhost:3000}") String frontendBaseUrl,
            @Value("${app.mail.cliq-alias:RUMLPARFUM}") String defaultCliqAlias) {
        this.emailSender = emailSender;
        this.templateService = templateService;
        this.frontendBaseUrl = stripTrailingSlash(frontendBaseUrl);
        this.defaultCliqAlias = (defaultCliqAlias == null || defaultCliqAlias.isBlank())
                ? "RUMLPARFUM"
                : defaultCliqAlias.trim();
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onOrderConfirmed(OrderConfirmedEvent event) {
        if (!hasRecipient(event.customerEmail(), "order_confirmed", event.orderId())) {
            return;
        }
        String lang = EmailTemplateService.normalizeLocale(event.locale());
        String cliqAlias = (event.cliqAlias() == null || event.cliqAlias().isBlank())
                ? defaultCliqAlias
                : event.cliqAlias();
        boolean isCliq = "CLIQ".equalsIgnoreCase(event.paymentMethod());
        boolean isTap = "TAP".equalsIgnoreCase(event.paymentMethod());

        Map<String, Object> vars = new HashMap<>();
        vars.put("orderId", event.orderId());
        vars.put("customerName", defaultName(event.customerName(), lang));
        vars.put("currency", event.currency() != null ? event.currency() : "JOD");
        vars.put("subtotal", safeAmount(event.subtotal()));
        vars.put("discountAmount", safeAmount(event.discountAmount()));
        vars.put("hasDiscount", event.discountAmount() != null && event.discountAmount().compareTo(BigDecimal.ZERO) > 0);
        vars.put("shippingFee", safeAmount(event.shippingFee()));
        vars.put("tax", safeAmount(event.tax()));
        vars.put("total", safeAmount(event.total()));
        vars.put("paymentMethod", event.paymentMethod());
        vars.put("isCliq", isCliq);
        vars.put("isTap", isTap);
        vars.put("cliqAlias", cliqAlias);
        vars.put("cliqReference", event.cliqReference() != null ? event.cliqReference() : event.orderId());
        vars.put("paymentReference", event.paymentReference());
        vars.put("items", event.items());

        String subject = isCliq
                ? ("ar".equals(lang)
                        ? "تأكيد الطلب وتعليمات الدفع عبر كليك - " + event.orderId()
                        : "Order Confirmation & CliQ Instructions - " + event.orderId())
                : isTap
                        ? ("ar".equals(lang)
                                ? "إيصال الدفع وتأكيد الطلب - " + event.orderId()
                                : "Payment Receipt & Order Confirmation - " + event.orderId())
                        : ("ar".equals(lang)
                                ? "تأكيد طلبك من رمل للعطور - " + event.orderId()
                                : "Your Ruml Parfum Order Confirmation - " + event.orderId());

        dispatchTemplate("order-confirmation", event.customerEmail(), subject, lang, vars,
                "order_confirmed", event.orderId());
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onOrderShipped(OrderShippedEvent event) {
        if (!hasRecipient(event.customerEmail(), "order_shipped", event.orderId())) {
            return;
        }
        String lang = EmailTemplateService.normalizeLocale(event.locale());
        Map<String, Object> vars = new HashMap<>();
        vars.put("orderId", event.orderId());
        vars.put("customerName", defaultName(event.customerName(), lang));
        vars.put("carrier", event.carrier());
        vars.put("trackingNumber", event.trackingNumber());

        String subject = "ar".equals(lang)
                ? "تم شحن طلبك - " + event.orderId()
                : "Your Ruml Parfum Order Has Shipped - " + event.orderId();

        dispatchTemplate("order-shipped", event.customerEmail(), subject, lang, vars,
                "order_shipped", event.orderId());
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onOrderCancelledOrRefunded(OrderCancelledOrRefundedEvent event) {
        if (!hasRecipient(event.customerEmail(), "order_cancelled_refunded", event.orderId())) {
            return;
        }
        String lang = EmailTemplateService.normalizeLocale(event.locale());
        boolean isRefund = "REFUNDED".equalsIgnoreCase(event.eventType())
                || "PARTIALLY_REFUNDED".equalsIgnoreCase(event.eventType());

        Map<String, Object> vars = new HashMap<>();
        vars.put("orderId", event.orderId());
        vars.put("customerName", defaultName(event.customerName(), lang));
        vars.put("eventType", event.eventType());
        vars.put("isRefund", isRefund);
        vars.put("currency", event.currency() != null ? event.currency() : "JOD");
        vars.put("amount", safeAmount(event.amount()));
        vars.put("reason", event.reason());
        vars.put("refundReference", event.refundReference());

        String subject = isRefund
                ? ("ar".equals(lang)
                        ? "تحديث استرداد المبلغ للطلب - " + event.orderId()
                        : "Refund Update for Order - " + event.orderId())
                : ("ar".equals(lang)
                        ? "تم إلغاء طلبك - " + event.orderId()
                        : "Order Cancelled - " + event.orderId());

        dispatchTemplate("order-cancelled-refunded", event.customerEmail(), subject, lang, vars,
                "order_cancelled_refunded", event.orderId());
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onEmailVerificationRequested(EmailVerificationRequestedEvent event) {
        if (!hasRecipient(event.email(), "email_verification", "<redacted>")) {
            return;
        }
        String lang = EmailTemplateService.normalizeLocale(event.locale());
        String encodedToken = URLEncoder.encode(event.verificationToken(), StandardCharsets.UTF_8);
        String verificationUrl = frontendBaseUrl + "/verify-email?token=" + encodedToken;

        Map<String, Object> vars = new HashMap<>();
        vars.put("name", defaultName(event.name(), lang));
        vars.put("verificationUrl", verificationUrl);
        vars.put("expiresHours", event.expiresHours());
        boolean hasWelcomePromo = event.welcomePromoCode() != null && !event.welcomePromoCode().isBlank();
        vars.put("hasWelcomePromo", hasWelcomePromo);
        vars.put("welcomePromoCode", hasWelcomePromo ? event.welcomePromoCode().trim() : null);

        String subject = "ar".equals(lang)
                ? "تأكيد بريدك الإلكتروني - رمل للعطور"
                : "Verify your Ruml Parfum email";

        dispatchTemplate("email-verification", event.email(), subject, lang, vars,
                "email_verification", "<redacted>");
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onPasswordResetRequested(PasswordResetRequestedEvent event) {
        if (!hasRecipient(event.email(), "password_reset", "<redacted>")) {
            return;
        }
        String lang = EmailTemplateService.normalizeLocale(event.locale());
        String encodedToken = URLEncoder.encode(event.resetToken(), StandardCharsets.UTF_8);
        String resetUrl = frontendBaseUrl + "/reset-password?token=" + encodedToken;

        Map<String, Object> vars = new HashMap<>();
        vars.put("name", defaultName(event.name(), lang));
        vars.put("resetUrl", resetUrl);
        vars.put("expiresMinutes", event.expiresMinutes());

        String subject = "ar".equals(lang)
                ? "إعادة تعيين كلمة المرور - رمل للعطور"
                : "Reset your Ruml Parfum password";

        dispatchTemplate("password-reset", event.email(), subject, lang, vars,
                "password_reset", "<redacted>");
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onContactMessageReceived(ContactMessageReceivedEvent event) {
        if (!hasRecipient(event.senderEmail(), "contact_received", event.messageId())) {
            return;
        }
        String lang = EmailTemplateService.normalizeLocale(event.locale());
        Map<String, Object> vars = new HashMap<>();
        vars.put("messageId", event.messageId());
        vars.put("senderName", defaultName(event.senderName(), lang));
        vars.put("subject", event.subject());

        String subject = "ar".equals(lang)
                ? "تم استلام رسالتك - رمل للعطور"
                : "We received your message - Ruml Parfum";

        dispatchTemplate("contact-acknowledgment", event.senderEmail(), subject, lang, vars,
                "contact_received", event.messageId());
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onContactMessageReplied(ContactMessageRepliedEvent event) {
        if (!hasRecipient(event.senderEmail(), "contact_replied", event.messageId())) {
            return;
        }
        String lang = EmailTemplateService.normalizeLocale(event.locale());
        Map<String, Object> vars = new HashMap<>();
        vars.put("messageId", event.messageId());
        vars.put("senderName", defaultName(event.senderName(), lang));
        vars.put("originalSubject", event.originalSubject());
        vars.put("replyBody", event.replyBody());

        String subject = "ar".equals(lang)
                ? "رد على استفسارك - رمل للعطور"
                : "Reply to your Ruml Parfum inquiry";

        dispatchTemplate("contact-reply", event.senderEmail(), subject, lang, vars,
                "contact_replied", event.messageId());
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onB2bQuoteReceived(B2bQuoteReceivedEvent event) {
        if (!hasRecipient(event.customerEmail(), "b2b_quote_received", event.quoteId())) {
            return;
        }
        String lang = EmailTemplateService.normalizeLocale(event.locale());
        Map<String, Object> vars = new HashMap<>();
        vars.put("quoteId", event.quoteId());
        vars.put("companyName", event.companyName() != null ? event.companyName() : "");
        vars.put("itemCount", event.itemCount());

        String subject = "ar".equals(lang)
                ? "تم استلام طلب عرض السعر للشركات - " + event.quoteId()
                : "B2B Quote Request Received - " + event.quoteId();

        dispatchTemplate("b2b-quote-received", event.customerEmail(), subject, lang, vars,
                "b2b_quote_received", event.quoteId());
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onB2bQuoteApproved(B2bQuoteApprovedEvent event) {
        if (!hasRecipient(event.customerEmail(), "b2b_quote_approved", event.quoteId())) {
            return;
        }
        String lang = EmailTemplateService.normalizeLocale(event.locale());
        Map<String, Object> vars = new HashMap<>();
        vars.put("quoteId", event.quoteId());
        vars.put("companyName", event.companyName() != null ? event.companyName() : "");
        vars.put("customPrice", event.customPrice());
        vars.put("minOrderQuantity", event.minOrderQuantity());
        vars.put("expirationDate", event.expirationDate() != null ? event.expirationDate().toString() : null);

        String subject = "ar".equals(lang)
                ? "تمت الموافقة على عرض السعر للشركات - " + event.quoteId()
                : "Your B2B Quote Has Been Approved - " + event.quoteId();

        dispatchTemplate("b2b-quote-approved", event.customerEmail(), subject, lang, vars,
                "b2b_quote_approved", event.quoteId());
    }

    private void dispatchTemplate(
            String templateName,
            String recipient,
            String subject,
            String lang,
            Map<String, Object> vars,
            String eventType,
            String referenceId) {
        try {
            RenderedEmail rendered = templateService.render(templateName, lang, vars);
            emailSender.sendMultipartEmail(recipient, subject, rendered.html(), rendered.text());
            log.info("email.event_dispatched type={} ref={} locale={}", eventType, referenceId, rendered.locale());
        } catch (RuntimeException ex) {
            log.error("email.event_error type={} ref={} errorType={} error='{}'",
                    eventType, referenceId, ex.getClass().getSimpleName(), ex.getMessage());
        }
    }

    private static boolean hasRecipient(String email, String eventType, String ref) {
        if (email == null || email.isBlank()) {
            log.warn("email.event_skipped reason=missing_recipient type={} ref={}", eventType, ref);
            return false;
        }
        return true;
    }

    private static String defaultName(String name, String lang) {
        if (name != null && !name.isBlank()) {
            return name.trim();
        }
        return "ar".equals(lang) ? "عميلنا العزيز" : "Valued Client";
    }

    private static BigDecimal safeAmount(BigDecimal value) {
        return value != null ? value : BigDecimal.ZERO;
    }

    private static String stripTrailingSlash(String url) {
        if (url == null || url.isBlank()) {
            return "http://localhost:3000";
        }
        String trimmed = url.trim();
        return trimmed.endsWith("/") ? trimmed.substring(0, trimmed.length() - 1) : trimmed;
    }
}
