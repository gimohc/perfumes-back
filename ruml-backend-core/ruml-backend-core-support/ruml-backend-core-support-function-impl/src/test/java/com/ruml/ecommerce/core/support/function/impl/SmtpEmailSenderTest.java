package com.ruml.ecommerce.core.support.function.impl;

import com.icegreen.greenmail.configuration.GreenMailConfiguration;
import com.icegreen.greenmail.junit5.GreenMailExtension;
import com.icegreen.greenmail.util.GreenMailUtil;
import com.icegreen.greenmail.util.ServerSetupTest;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import java.util.Properties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SmtpEmailSenderTest {

    @RegisterExtension
    static GreenMailExtension greenMail = new GreenMailExtension(ServerSetupTest.SMTP)
            .withConfiguration(GreenMailConfiguration.aConfig().withDisabledAuthentication())
            .withPerMethodLifecycle(true);

    @Mock
    private JavaMailSender mailSender;

    private JavaMailSenderImpl greenMailSender() {
        JavaMailSenderImpl sender = new JavaMailSenderImpl();
        sender.setHost("127.0.0.1");
        sender.setPort(greenMail.getSmtp().getPort());
        Properties props = sender.getJavaMailProperties();
        props.put("mail.smtp.auth", "false");
        props.put("mail.smtp.starttls.enable", "false");
        return sender;
    }

    @Test
    void sendsMultipartHtmlAndPlainTextMessageViaSmtp() throws Exception {
        SmtpEmailSender sender = new SmtpEmailSender(greenMailSender(), "concierge@rumlparfum.jo", 3, 10L);

        sender.sendMultipartEmail(
                "buyer@ruml.jo\r\n",
                "Order\r\nConfirmation",
                "<html><body><h1>Thank you</h1></body></html>",
                "Thank you for your order");

        greenMail.waitForIncomingEmail(2000, 1);
        MimeMessage[] received = greenMail.getReceivedMessages();
        assertEquals(1, received.length);
        MimeMessage msg = received[0];
        assertEquals("concierge@rumlparfum.jo", msg.getFrom()[0].toString());
        assertEquals("buyer@ruml.jo", msg.getAllRecipients()[0].toString());
        assertEquals("OrderConfirmation", msg.getSubject());
        assertTrue(msg.getContentType().toLowerCase().contains("multipart/"));
        String raw = GreenMailUtil.getWholeMessage(msg);
        assertTrue(raw.contains("text/plain"));
        assertTrue(raw.contains("text/html"));
        assertTrue(raw.contains("<h1>Thank you</h1>"));
        assertTrue(raw.contains("Thank you for your order"));
    }

    @Test
    void retriesThreeTimesOnTransientFailureAndSucceeds() {
        when(mailSender.createMimeMessage()).thenAnswer(inv -> new MimeMessage((Session) null));
        doThrow(new MailSendException("SMTP timeout"))
                .doThrow(new MailSendException("SMTP busy"))
                .doNothing()
                .when(mailSender).send(any(MimeMessage.class));

        SmtpEmailSender sender = new SmtpEmailSender(mailSender, "concierge@rumlparfum.jo", 3, 1L);

        assertDoesNotThrow(() -> sender.sendMultipartEmail(
                "buyer@ruml.jo", "Retry Test", "<p>Hi</p>", "Hi"));
        verify(mailSender, times(3)).send(any(MimeMessage.class));
    }

    @Test
    void abortsRetryLoopImmediatelyWhenInterruptedDuringBackoff() {
        when(mailSender.createMimeMessage()).thenAnswer(inv -> new MimeMessage((Session) null));
        doThrow(new MailSendException("SMTP timeout")).when(mailSender).send(any(MimeMessage.class));

        SmtpEmailSender sender = new SmtpEmailSender(mailSender, "concierge@rumlparfum.jo", 5, 50L);

        Thread.currentThread().interrupt();
        try {
            assertDoesNotThrow(() -> sender.sendEmail("buyer@ruml.jo", "Interrupt Test", "Body"));
            assertTrue(Thread.currentThread().isInterrupted());
        } finally {
            Thread.interrupted();
        }
        verify(mailSender, times(1)).send(any(MimeMessage.class));
    }

    @Test
    void exhaustsRetriesWithoutThrowingToCaller() {
        when(mailSender.createMimeMessage()).thenAnswer(inv -> new MimeMessage((Session) null));
        doThrow(new MailSendException("SMTP down"))
                .when(mailSender).send(any(MimeMessage.class));

        SmtpEmailSender sender = new SmtpEmailSender(mailSender, "concierge@rumlparfum.jo", 3, 1L);

        assertDoesNotThrow(() -> sender.sendEmail("buyer@ruml.jo", "Down Test", "Body"));
        verify(mailSender, times(3)).send(any(MimeMessage.class));
    }

    @Test
    void skipsDeliveryCleanlyWhenMailSenderIsNotConfigured() {
        SmtpEmailSender sender = new SmtpEmailSender((JavaMailSender) null, "concierge@rumlparfum.jo");

        assertDoesNotThrow(() -> sender.sendEmail("buyer@ruml.jo", "Hello", "Body"));
    }

    @Test
    void rejectsBlankOrInvalidRecipientAddresses() {
        SmtpEmailSender sender = new SmtpEmailSender(mailSender, "concierge@rumlparfum.jo");

        assertThrows(IllegalArgumentException.class, () -> sender.sendEmail(" ", "Sub", "Body"));
        assertThrows(IllegalArgumentException.class, () -> sender.sendEmail(null, "Sub", "Body"));
        assertThrows(IllegalArgumentException.class, () -> sender.sendEmail("not-an-email", "Sub", "Body"));
    }

    @Test
    void usesDefaultFromAddressWhenBlank() throws Exception {
        SmtpEmailSender sender = new SmtpEmailSender(greenMailSender(), "  ", 1, 0L);

        sender.sendEmail("buyer@ruml.jo", "Welcome", "Hi");

        greenMail.waitForIncomingEmail(2000, 1);
        MimeMessage[] received = greenMail.getReceivedMessages();
        assertEquals(1, received.length);
        assertEquals("concierge@rumlparfum.jo", received[0].getFrom()[0].toString());
    }
}
