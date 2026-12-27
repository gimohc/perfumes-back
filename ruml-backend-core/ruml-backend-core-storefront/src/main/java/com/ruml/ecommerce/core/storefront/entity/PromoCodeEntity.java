package com.ruml.ecommerce.core.storefront.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Locale;

@Entity
@Table(name = "promo_codes")
public class PromoCodeEntity {

    @Id
    @Column(name = "id", nullable = false)
    private String id;

    @Column(name = "code", nullable = false, length = 64)
    private String code;

    @Column(name = "discount_type", nullable = false, length = 32)
    private String discountType;

    @Column(name = "value", nullable = false, precision = 19, scale = 2)
    private BigDecimal value;

    @Column(name = "min_order_jod", nullable = false, precision = 19, scale = 2)
    private BigDecimal minOrderJod = BigDecimal.ZERO;

    @Column(name = "max_uses")
    private Integer maxUses;

    @Column(name = "used_count", nullable = false)
    private int usedCount = 0;

    @Column(name = "per_user_limit")
    private Integer perUserLimit;

    @Column(name = "starts_at")
    private Instant startsAt;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

    @Column(name = "stackable", nullable = false)
    private boolean stackable = false;

    @Column(name = "description", length = 500)
    private String description;

    @Column(name = "issued_to_email", length = 255)
    private String issuedToEmail;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    protected PromoCodeEntity() {}

    public PromoCodeEntity(
            String id,
            String code,
            String discountType,
            BigDecimal value,
            BigDecimal minOrderJod,
            Integer maxUses,
            Integer perUserLimit,
            Instant startsAt,
            Instant expiresAt,
            boolean isActive,
            boolean stackable,
            String description,
            String issuedToEmail) {
        this.id = id;
        this.code = normalizeCode(code);
        this.discountType = normalizeType(discountType);
        this.value = value;
        this.minOrderJod = minOrderJod != null ? minOrderJod : BigDecimal.ZERO;
        this.maxUses = maxUses;
        this.usedCount = 0;
        this.perUserLimit = perUserLimit;
        this.startsAt = startsAt;
        this.expiresAt = expiresAt;
        this.isActive = isActive;
        this.stackable = stackable;
        this.description = trimToNull(description);
        this.issuedToEmail = trimToLower(issuedToEmail);
    }

    public void update(
            String code,
            String discountType,
            BigDecimal value,
            BigDecimal minOrderJod,
            Integer maxUses,
            Integer perUserLimit,
            Instant startsAt,
            Instant expiresAt,
            Boolean isActive,
            Boolean stackable,
            String description) {
        if (code != null && !code.isBlank()) {
            this.code = normalizeCode(code);
        }
        if (discountType != null && !discountType.isBlank()) {
            this.discountType = normalizeType(discountType);
        }
        if (value != null) {
            this.value = value;
        }
        if (minOrderJod != null) {
            this.minOrderJod = minOrderJod;
        }
        this.maxUses = maxUses;
        this.perUserLimit = perUserLimit;
        this.startsAt = startsAt;
        this.expiresAt = expiresAt;
        if (isActive != null) {
            this.isActive = isActive;
        }
        if (stackable != null) {
            this.stackable = stackable;
        }
        this.description = trimToNull(description);
    }

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        if (this.createdAt == null) this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }

    private static String normalizeCode(String raw) {
        return raw == null ? null : raw.trim().toUpperCase(Locale.ROOT);
    }

    private static String normalizeType(String raw) {
        return raw == null ? null : raw.trim().toUpperCase(Locale.ROOT);
    }

    private static String trimToNull(String raw) {
        if (raw == null) return null;
        String trimmed = raw.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String trimToLower(String raw) {
        String trimmed = trimToNull(raw);
        return trimmed == null ? null : trimmed.toLowerCase(Locale.ROOT);
    }

    public String getId() { return id; }
    public String getCode() { return code; }
    public String getDiscountType() { return discountType; }
    public BigDecimal getValue() { return value; }
    public BigDecimal getMinOrderJod() { return minOrderJod; }
    public Integer getMaxUses() { return maxUses; }
    public int getUsedCount() { return usedCount; }
    public Integer getPerUserLimit() { return perUserLimit; }
    public Instant getStartsAt() { return startsAt; }
    public Instant getExpiresAt() { return expiresAt; }
    public boolean isActive() { return isActive; }
    public boolean isStackable() { return stackable; }
    public String getDescription() { return description; }
    public String getIssuedToEmail() { return issuedToEmail; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public Long getVersion() { return version; }
}
