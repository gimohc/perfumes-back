package com.ruml.ecommerce.core.storefront.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Locale;

@Entity
@Table(name = "promo_redemptions")
public class PromoRedemptionEntity {

    @Id
    @Column(name = "id", nullable = false)
    private String id;

    @Column(name = "promo_id", nullable = false)
    private String promoId;

    @Column(name = "order_id", nullable = false)
    private String orderId;

    @Column(name = "user_id")
    private String userId;

    @Column(name = "email")
    private String email;

    @Column(name = "discount_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal discountAmount = BigDecimal.ZERO;

    @Column(name = "redeemed_at", nullable = false, updatable = false)
    private Instant redeemedAt;

    protected PromoRedemptionEntity() {}

    public PromoRedemptionEntity(
            String id,
            String promoId,
            String orderId,
            String userId,
            String email,
            BigDecimal discountAmount,
            Instant redeemedAt) {
        this.id = id;
        this.promoId = promoId;
        this.orderId = orderId;
        this.userId = (userId == null || userId.isBlank()) ? null : userId.trim();
        this.email = (email == null || email.isBlank()) ? null : email.trim().toLowerCase(Locale.ROOT);
        this.discountAmount = discountAmount != null ? discountAmount : BigDecimal.ZERO;
        this.redeemedAt = redeemedAt != null ? redeemedAt : Instant.now();
    }

    @PrePersist
    protected void onCreate() {
        if (this.redeemedAt == null) {
            this.redeemedAt = Instant.now();
        }
    }

    public String getId() { return id; }
    public String getPromoId() { return promoId; }
    public String getOrderId() { return orderId; }
    public String getUserId() { return userId; }
    public String getEmail() { return email; }
    public BigDecimal getDiscountAmount() { return discountAmount; }
    public Instant getRedeemedAt() { return redeemedAt; }
}
