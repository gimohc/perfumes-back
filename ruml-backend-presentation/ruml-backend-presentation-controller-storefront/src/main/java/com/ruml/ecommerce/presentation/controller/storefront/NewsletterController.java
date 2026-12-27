package com.ruml.ecommerce.presentation.controller.storefront;

import com.ruml.ecommerce.core.shared.usecase.WelcomePromoIssuer;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContext;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContextHolder;
import com.ruml.ecommerce.core.storefront.dao.NewsletterSubscriberRepository;
import com.ruml.ecommerce.core.storefront.entity.NewsletterSubscriberEntity;
import com.ruml.ecommerce.core.support.function.EmailSender;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Newsletter", description = "VIP newsletter signup & welcome promo code issuance API")
@RequestMapping("/api/newsletter")
public class NewsletterController {

    private static final Logger log = LoggerFactory.getLogger(NewsletterController.class);

    private final NewsletterSubscriberRepository subscriberRepository;
    private final WelcomePromoIssuer welcomePromoIssuer;
    private final EmailSender emailSender;

    public NewsletterController(
            NewsletterSubscriberRepository subscriberRepository,
            WelcomePromoIssuer welcomePromoIssuer,
            EmailSender emailSender) {
        this.subscriberRepository = subscriberRepository;
        this.welcomePromoIssuer = welcomePromoIssuer;
        this.emailSender = emailSender;
    }

    @PostMapping("/subscribe")
    @Transactional
    @Operation(summary = "Subscribe to newsletter and receive a single-use 10% OFF welcome code")
    public ResponseEntity<SubscribeResponse> subscribe(@Valid @RequestBody SubscribeRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        String locale = resolveLocale(request.locale());
        boolean isAr = locale.startsWith("ar");

        Optional<NewsletterSubscriberEntity> existing = subscriberRepository.findByEmailIgnoreCase(normalizedEmail);
        if (existing.isPresent()) {
            String code = existing.get().getWelcomePromoCode();
            if (code == null || code.isBlank()) {
                code = welcomePromoIssuer.issueWelcomePromo(normalizedEmail, locale).orElse(null);
            }
            String message = isAr
                    ? "أنت مشترك بالفعل في نادي رمل الملكي."
                    : "You are already subscribed to the Ruml VIP Club.";
            return ResponseEntity.ok(new SubscribeResponse(true, true, normalizedEmail, code, message));
        }

        String welcomeCode = welcomePromoIssuer.issueWelcomePromo(normalizedEmail, locale).orElse(null);
        NewsletterSubscriberEntity subscriber = new NewsletterSubscriberEntity(
                UUID.randomUUID().toString(),
                normalizedEmail,
                locale,
                welcomeCode,
                Instant.now());
        subscriberRepository.save(subscriber);

        if (welcomeCode != null) {
            dispatchWelcomeEmailSafely(normalizedEmail, welcomeCode, isAr);
        }

        String message = isAr
                ? "مرحباً بك في نادي رمل الملكي! إليك رمز الخصم الترحيبي بنسبة 10%."
                : "Welcome to the Ruml VIP Club! Here is your 10% OFF welcome code.";
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new SubscribeResponse(true, false, normalizedEmail, welcomeCode, message));
    }

    private void dispatchWelcomeEmailSafely(String to, String code, boolean isAr) {
        String subject = isAr
                ? "رمز الخصم الترحيبي 10% من رمل للعطور"
                : "Your Ruml Parfum 10% OFF Welcome Code";
        String body = isAr
                ? "شكراً لانضمامك إلى نادي رمل الملكي! استخدم رمز الخصم التالي للحصول على خصم 10% على طلبك الأول (صالح لمدة 30 يوماً): " + code
                : "Welcome to the Ruml VIP Club! Use your single-use promo code for 10% OFF your first bespoke creation (valid for 30 days): " + code;
        try {
            emailSender.sendEmail(to, subject, body);
        } catch (RuntimeException ex) {
            log.warn("Failed to dispatch newsletter welcome email to '{}': {}", to, ex.getMessage());
        }
    }

    private static String resolveLocale(String requested) {
        if (requested != null && !requested.isBlank()) {
            return requested.trim().toLowerCase(Locale.ROOT).startsWith("ar") ? "ar" : "en";
        }
        RequesterContext ctx = RequesterContextHolder.getContext();
        if (ctx != null && ctx.locale() != null && "ar".equalsIgnoreCase(ctx.locale().getLanguage())) {
            return "ar";
        }
        return "en";
    }

    public record SubscribeRequest(
            @NotBlank @Email @Size(max = 255) String email,
            @Size(max = 16) String locale
    ) {}

    public record SubscribeResponse(
            boolean subscribed,
            boolean alreadySubscribed,
            String email,
            String welcomePromoCode,
            String message
    ) {}
}
