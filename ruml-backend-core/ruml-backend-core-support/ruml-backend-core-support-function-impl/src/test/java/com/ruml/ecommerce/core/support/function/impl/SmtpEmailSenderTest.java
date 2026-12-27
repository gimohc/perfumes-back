package com.ruml.ecommerce.core.support.function.impl;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class SmtpEmailSenderTest {

    @Mock
    private JavaMailSender mailSender;

    @Test
    void sendsSanitizedSimpleMailMessageViaJavaMailSender() {
        SmtpEmailSender sender = new SmtpEmailSender(mailSender, "concierge@rumlparfum.jo");

        sender.sendEmail("buyer@ruml.jo\r\n", "Reset\r\nPassword", "Your reset token is abc123");

        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());

        SimpleMailMessage msg = captor.getValue();
        assertEquals("concierge@rumlparfum.jo", msg.getFrom());
        assertArrayEquals(new String[]{"buyer@ruml.jo"}, msg.getTo());
        assertEquals("ResetPassword", msg.getSubject());
        assertEquals("Your reset token is abc123", msg.getText());
    }

    @Test
    void skipsDeliveryCleanlyWhenMailSenderIsNotConfigured() {
        SmtpEmailSender sender = new SmtpEmailSender(null, "concierge@rumlparfum.jo");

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
    void usesDefaultFromAddressWhenBlank() {
        SmtpEmailSender sender = new SmtpEmailSender(mailSender, "  ");

        sender.sendEmail("buyer@ruml.jo", "Welcome", "Hi");

        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());
        assertEquals("concierge@rumlparfum.jo", captor.getValue().getFrom());
    }
}
