package com.ruml.ecommerce.presentation.controller.main;

import com.icegreen.greenmail.configuration.GreenMailConfiguration;
import com.icegreen.greenmail.junit5.GreenMailExtension;
import com.icegreen.greenmail.util.GreenMailUtil;
import com.icegreen.greenmail.util.ServerSetupTest;
import com.ruml.ecommerce.core.shared.event.B2bQuoteApprovedEvent;
import com.ruml.ecommerce.core.shared.event.B2bQuoteReceivedEvent;
import com.ruml.ecommerce.core.shared.event.ContactMessageReceivedEvent;
import com.ruml.ecommerce.core.shared.event.ContactMessageRepliedEvent;
import com.ruml.ecommerce.core.shared.event.EmailVerificationRequestedEvent;
import com.ruml.ecommerce.core.shared.event.OrderCancelledOrRefundedEvent;
import com.ruml.ecommerce.core.shared.event.OrderConfirmedEvent;
import com.ruml.ecommerce.core.shared.event.OrderConfirmedEvent.OrderLineSummary;
import com.ruml.ecommerce.core.shared.event.OrderShippedEvent;
import com.ruml.ecommerce.core.shared.event.PasswordResetRequestedEvent;
import com.ruml.ecommerce.core.support.function.impl.EmailTemplateService;
import com.ruml.ecommerce.core.support.function.impl.SmtpEmailSender;
import com.ruml.ecommerce.presentation.spring.email.EmailNotificationListener;
import jakarta.mail.BodyPart;
import jakarta.mail.Multipart;
import jakarta.mail.internet.MimeMessage;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Properties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.mail.javamail.JavaMailSenderImpl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EmailNotificationIntegrationTest {

    @RegisterExtension
    static GreenMailExtension greenMail = new GreenMailExtension(ServerSetupTest.SMTP)
            .withConfiguration(GreenMailConfiguration.aConfig().withDisabledAuthentication())
            .withPerMethodLifecycle(true);

    private EmailNotificationListener newListener() {
        JavaMailSenderImpl mailSender = new JavaMailSenderImpl();
        mailSender.setHost("127.0.0.1");
        mailSender.setPort(greenMail.getSmtp().getPort());
        mailSender.setDefaultEncoding(StandardCharsets.UTF_8.name());
        Properties props = mailSender.getJavaMailProperties();
        props.put("mail.smtp.auth", "false");
        props.put("mail.smtp.starttls.enable", "false");

        SmtpEmailSender smtpSender = new SmtpEmailSender(mailSender, "concierge@rumlparfum.jo", 3, 10L);
        return new EmailNotificationListener(
                smtpSender,
                new EmailTemplateService(),
                "https://rumlparfum.jo",
                "RUMLPARFUM");
    }

    @Test
    void deliversMultipartOrderConfirmationWithCliqInstructionsInEnglishAndArabic() throws Exception {
        EmailNotificationListener listener = newListener();
        OrderConfirmedEvent cliqEn = new OrderConfirmedEvent(
                "ORD-1001", "buyer@ruml.jo", "Sara", "JOD",
                new BigDecimal("100.00"), BigDecimal.ZERO, new BigDecimal("4.00"),
                new BigDecimal("16.00"), new BigDecimal("120.00"),
                "CLIQ", "RUMLPARFUM", "CLIQ-REF-1001", null,
                List.of(new OrderLineSummary("Oud Royale 100ml", 1, new BigDecimal("100.00"), new BigDecimal("100.00"))),
                "en");
        OrderConfirmedEvent tapAr = new OrderConfirmedEvent(
                "ORD-1002", "buyer2@ruml.jo", "سارة", "JOD",
                new BigDecimal("100.00"), BigDecimal.ZERO, new BigDecimal("4.00"),
                new BigDecimal("16.00"), new BigDecimal("120.00"),
                "TAP", null, null, "chg_live_789",
                List.of(new OrderLineSummary("Oud Royale 100ml", 1, new BigDecimal("100.00"), new BigDecimal("100.00"))),
                "ar");

        listener.onOrderConfirmed(cliqEn);
        listener.onOrderConfirmed(tapAr);

        assertTrue(greenMail.waitForIncomingEmail(3000, 2));
        MimeMessage[] messages = greenMail.getReceivedMessages();
        assertEquals(2, messages.length);

        String enBody = decodedWholeMessage(messages[0]);
        assertTrue(enBody.contains("ORD-1001"));
        assertTrue(enBody.contains("RUMLPARFUM"));
        assertTrue(enBody.contains("CLIQ-REF-1001"));
        assertTrue(enBody.contains("Oud Royale 100ml"));
        assertTrue(messages[0].getContentType().toLowerCase().contains("multipart/"));

        String arBody = decodedWholeMessage(messages[1]);
        assertTrue(arBody.contains("ORD-1002"));
        assertTrue(arBody.contains("chg_live_789"));
        assertTrue(arBody.contains("dir=\"rtl\""));
    }

    @Test
    void deliversPasswordResetAndEmailVerificationWithoutLeakingTokensInToString() throws Exception {
        EmailNotificationListener listener = newListener();
        String secretReset = "rst_super_secret_token_987654";
        String secretVerify = "ver_super_secret_token_123456";

        PasswordResetRequestedEvent resetEvent = new PasswordResetRequestedEvent(
                "user@ruml.jo", "Omar", secretReset, 15, "en");
        EmailVerificationRequestedEvent verifyEvent = new EmailVerificationRequestedEvent(
                "user@ruml.jo", "Omar", secretVerify, 24, "ar", "WELCOME-OMAR10");
        EmailVerificationRequestedEvent verifyEnEvent = new EmailVerificationRequestedEvent(
                "user2@ruml.jo", "Sara", secretVerify, 24, "en", "WELCOME-SARA10");

        assertFalse(resetEvent.toString().contains(secretReset));
        assertFalse(verifyEvent.toString().contains(secretVerify));

        listener.onPasswordResetRequested(resetEvent);
        listener.onEmailVerificationRequested(verifyEvent);
        listener.onEmailVerificationRequested(verifyEnEvent);

        assertTrue(greenMail.waitForIncomingEmail(3000, 3));
        MimeMessage[] messages = greenMail.getReceivedMessages();
        assertEquals(3, messages.length);

        String resetRaw = decodedWholeMessage(messages[0]);
        assertTrue(resetRaw.contains("https://rumlparfum.jo/reset-password?token=" + secretReset));
        assertTrue(resetRaw.contains("15"));
        assertTrue(resetRaw.contains("text/html"));
        assertTrue(resetRaw.contains("text/plain"));

        String verifyRaw = decodedWholeMessage(messages[1]);
        assertTrue(verifyRaw.contains("https://rumlparfum.jo/verify-email?token=" + secretVerify));
        assertTrue(verifyRaw.contains("WELCOME-OMAR10"));
        assertTrue(verifyRaw.contains("dir=\"rtl\""));

        String verifyEnRaw = decodedWholeMessage(messages[2]);
        assertTrue(verifyEnRaw.contains("WELCOME-SARA10"));
        assertTrue(verifyEnRaw.contains("dir=\"ltr\""));
    }

    @Test
    void deliversShippedCancelledContactAndB2bTemplates() throws Exception {
        EmailNotificationListener listener = newListener();

        listener.onOrderShipped(new OrderShippedEvent(
                "ORD-200", "c@ruml.jo", "Lina", "Aramex", "ARX-999", "en"));
        listener.onOrderCancelledOrRefunded(new OrderCancelledOrRefundedEvent(
                "ORD-201", "c@ruml.jo", "Lina", "REFUNDED", "JOD",
                new BigDecimal("50.00"), "Customer requested", "re_123", "en"));
        listener.onContactMessageReceived(new ContactMessageReceivedEvent(
                "MSG-1", "c@ruml.jo", "Lina", "Wholesale inquiry", "en"));
        listener.onContactMessageReplied(new ContactMessageRepliedEvent(
                "MSG-1", "c@ruml.jo", "Lina", "Wholesale inquiry", "We have replied!", "en"));
        listener.onB2bQuoteReceived(new B2bQuoteReceivedEvent(
                "Q-1", "b2b@acme.jo", "Acme Corp", 3, "en"));
        listener.onB2bQuoteApproved(new B2bQuoteApprovedEvent(
                "Q-1", "b2b@acme.jo", "Acme Corp", new BigDecimal("42.00"), 50,
                Instant.parse("2027-06-01T00:00:00Z"), "en"));

        assertTrue(greenMail.waitForIncomingEmail(4000, 6));
        MimeMessage[] messages = greenMail.getReceivedMessages();
        assertEquals(6, messages.length);

        assertTrue(decodedWholeMessage(messages[0]).contains("ARX-999"));
        assertTrue(decodedWholeMessage(messages[1]).contains("re_123"));
        assertTrue(decodedWholeMessage(messages[2]).contains("MSG-1"));
        assertTrue(decodedWholeMessage(messages[3]).contains("We have replied!"));
        assertTrue(decodedWholeMessage(messages[4]).contains("Q-1"));
        assertTrue(decodedWholeMessage(messages[5]).contains("42.00"));
    }

    private static String decodedWholeMessage(MimeMessage msg) {
        StringBuilder sb = new StringBuilder();
        try {
            sb.append(GreenMailUtil.getWholeMessage(msg)).append('\n');
            extractPartText(msg.getContent(), sb);
        } catch (Exception ex) {
            throw new RuntimeException("Failed to decode MIME message", ex);
        }
        return sb.toString();
    }

    private static void extractPartText(Object content, StringBuilder sb) throws Exception {
        if (content instanceof String s) {
            sb.append(s).append('\n');
        } else if (content instanceof Multipart mp) {
            for (int i = 0; i < mp.getCount(); i++) {
                BodyPart part = mp.getBodyPart(i);
                sb.append("PART_TYPE:").append(part.getContentType()).append('\n');
                extractPartText(part.getContent(), sb);
            }
        }
    }
}
