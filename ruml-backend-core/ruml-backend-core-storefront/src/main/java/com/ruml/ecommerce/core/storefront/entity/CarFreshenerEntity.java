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

@Entity
@Table(name = "car_fresheners")
public class CarFreshenerEntity {

    @Id
    @Column(name = "id", nullable = false)
    private String id;

    @Column(name = "title_en", nullable = false)
    private String titleEn;

    @Column(name = "title_ar", nullable = false)
    private String titleAr;

    @Column(name = "scent_id")
    private String scentId;

    @Column(name = "logo_url", length = 1024)
    private String logoUrl;

    @Column(name = "default_text")
    private String defaultText;

    @Column(name = "price", nullable = false, precision = 19, scale = 2)
    private BigDecimal price = BigDecimal.ZERO;

    @Column(name = "moq", nullable = false)
    private int moq = 1;

    @Column(name = "stock_quantity", nullable = false)
    private int stockQuantity;

    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    protected CarFreshenerEntity() {}

    public CarFreshenerEntity(String id, String titleEn, String titleAr, String scentId,
                              String logoUrl, String defaultText, BigDecimal price,
                              int moq, int stockQuantity, boolean isActive) {
        this.id = id;
        this.titleEn = titleEn;
        this.titleAr = titleAr;
        this.scentId = scentId;
        this.logoUrl = logoUrl;
        this.defaultText = defaultText;
        this.price = price != null ? price : BigDecimal.ZERO;
        this.moq = moq > 0 ? moq : 1;
        this.stockQuantity = stockQuantity;
        this.isActive = isActive;
    }

    public void update(String titleEn, String titleAr, String scentId, String logoUrl,
                       String defaultText, BigDecimal price, Integer moq,
                       Integer stockQuantity, Boolean isActive) {
        this.titleEn = titleEn;
        this.titleAr = titleAr;
        this.scentId = scentId;
        this.logoUrl = logoUrl;
        this.defaultText = defaultText;
        if (price != null) this.price = price;
        if (moq != null && moq > 0) this.moq = moq;
        if (stockQuantity != null) this.stockQuantity = stockQuantity;
        if (isActive != null) this.isActive = isActive;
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

    public String getId() { return id; }
    public String getTitleEn() { return titleEn; }
    public String getTitleAr() { return titleAr; }
    public String getScentId() { return scentId; }
    public String getLogoUrl() { return logoUrl; }
    public String getDefaultText() { return defaultText; }
    public BigDecimal getPrice() { return price; }
    public int getMoq() { return moq; }
    public int getStockQuantity() { return stockQuantity; }
    public boolean isActive() { return isActive; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
