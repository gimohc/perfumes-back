package com.ruml.ecommerce.presentation.controller.storefront;

import com.ruml.ecommerce.core.shared.usecase.WelcomePromoIssuer;
import com.ruml.ecommerce.core.storefront.dao.NewsletterSubscriberRepository;
import com.ruml.ecommerce.core.storefront.entity.NewsletterSubscriberEntity;
import com.ruml.ecommerce.core.support.function.EmailSender;
import com.ruml.ecommerce.presentation.controller.storefront.NewsletterController.SubscribeRequest;
import com.ruml.ecommerce.presentation.controller.storefront.NewsletterController.SubscribeResponse;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NewsletterControllerTest {

    @Mock
    private NewsletterSubscriberRepository subscriberRepository;

    @Mock
    private WelcomePromoIssuer welcomePromoIssuer;

    @Mock
    private EmailSender emailSender;

    @Test
    void subscribeSavesNewSubscriberIssuesWelcomeCodeAndSendsEmail() {
        when(subscriberRepository.findByEmailIgnoreCase("vip@ruml.jo")).thenReturn(Optional.empty());
        when(welcomePromoIssuer.issueWelcomePromo("vip@ruml.jo", "en")).thenReturn(Optional.of("WELCOME-ABC12345"));
        when(subscriberRepository.save(any(NewsletterSubscriberEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        NewsletterController controller = new NewsletterController(subscriberRepository, welcomePromoIssuer, emailSender);
        ResponseEntity<SubscribeResponse> res = controller.subscribe(new SubscribeRequest("  VIP@Ruml.JO ", "en"));

        assertEquals(HttpStatus.CREATED, res.getStatusCode());
        assertTrue(res.getBody().subscribed());
        assertFalse(res.getBody().alreadySubscribed());
        assertEquals("vip@ruml.jo", res.getBody().email());
        assertEquals("WELCOME-ABC12345", res.getBody().welcomePromoCode());

        ArgumentCaptor<String> bodyCaptor = ArgumentCaptor.forClass(String.class);
        verify(emailSender).sendEmail(eq("vip@ruml.jo"), anyString(), bodyCaptor.capture());
        assertTrue(bodyCaptor.getValue().contains("WELCOME-ABC12345"));
    }

    @Test
    void repeatSubscribeIsIdempotentAndDoesNotGenerateNewCode() {
        NewsletterSubscriberEntity existing = new NewsletterSubscriberEntity(
                "sub-1", "vip@ruml.jo", "en", "WELCOME-EXISTING", Instant.now());
        when(subscriberRepository.findByEmailIgnoreCase("vip@ruml.jo")).thenReturn(Optional.of(existing));

        NewsletterController controller = new NewsletterController(subscriberRepository, welcomePromoIssuer, emailSender);
        ResponseEntity<SubscribeResponse> res = controller.subscribe(new SubscribeRequest("vip@ruml.jo", "en"));

        assertEquals(HttpStatus.OK, res.getStatusCode());
        assertTrue(res.getBody().subscribed());
        assertTrue(res.getBody().alreadySubscribed());
        assertEquals("WELCOME-EXISTING", res.getBody().welcomePromoCode());

        verify(subscriberRepository, never()).save(any());
        verify(welcomePromoIssuer, never()).issueWelcomePromo(anyString(), anyString());
        verify(emailSender, never()).sendEmail(anyString(), anyString(), anyString());
    }

    @Test
    void subscribeSucceedsEvenWhenEmailDeliveryFails() {
        when(subscriberRepository.findByEmailIgnoreCase("ar@ruml.jo")).thenReturn(Optional.empty());
        when(welcomePromoIssuer.issueWelcomePromo("ar@ruml.jo", "ar")).thenReturn(Optional.of("WELCOME-AR123456"));
        when(subscriberRepository.save(any(NewsletterSubscriberEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        doThrow(new RuntimeException("SMTP unavailable")).when(emailSender).sendEmail(anyString(), anyString(), anyString());

        NewsletterController controller = new NewsletterController(subscriberRepository, welcomePromoIssuer, emailSender);
        ResponseEntity<SubscribeResponse> res = controller.subscribe(new SubscribeRequest("ar@ruml.jo", "ar"));

        assertEquals(HttpStatus.CREATED, res.getStatusCode());
        assertEquals("WELCOME-AR123456", res.getBody().welcomePromoCode());
        assertTrue(res.getBody().message().contains("مرحباً"));
    }
}
