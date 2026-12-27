package com.ruml.ecommerce.core.storefront.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Locale;

@Entity
@Table(name = "newsletter_subscribers")
public class NewsletterSubscriberEntity {

    @Id
    @Column(name = "id", nullable = false)
    private String id;

    @Column(name = "email", nullable = false)
    private String email;

    @Column(name = "locale", nullable = false, length = 16)
    private String locale = "en";

    @Column(name = "welcome_promo_code", length = 64)
    private String welcomePromoCode;

    @Column(name = "subscribed_at", nullable = false, updatable = false)
    private Instant subscribedAt;

    protected NewsletterSubscriberEntity() {}

    public NewsletterSubscriberEntity(
            String id,
            String email,
            String locale,
            String welcomePromoCode,
            Instant subscribedAt) {
        this.id = id;
        this.email = email == null ? null : email.trim().toLowerCase(Locale.ROOT);
        this.locale = (locale == null || locale.isBlank()) ? "en" : locale.trim().toLowerCase(Locale.ROOT);
        this.welcomePromoCode = (welcomePromoCode == null || welcomePromoCode.isBlank())
                ? null
                : welcomePromoCode.trim().toUpperCase(Locale.ROOT);
        this.subscribedAt = subscribedAt != null ? subscribedAt : Instant.now();
    }

    @PrePersist
    protected void onCreate() {
        if (this.subscribedAt == null) {
            this.subscribedAt = Instant.now();
        }
    }

    public String getId() { return id; }
    public String getEmail() { return email; }
    public String getLocale() { return locale; }
    public String getWelcomePromoCode() { return welcomePromoCode; }
    public Instant getSubscribedAt() { return subscribedAt; }
}
