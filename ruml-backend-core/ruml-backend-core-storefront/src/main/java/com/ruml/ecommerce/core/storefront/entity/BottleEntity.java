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
@Table(name = "bottles")
public class BottleEntity {

    @Id
    @Column(name = "id", nullable = false)
    private String id;

    @Column(name = "title_en", nullable = false)
    private String titleEn;

    @Column(name = "title_ar", nullable = false)
    private String titleAr;

    @Column(name = "capacity_en", length = 100)
    private String capacityEn;

    @Column(name = "variant_en")
    private String variantEn;

    @Column(name = "variant_ar")
    private String variantAr;

    @Column(name = "sub_en", length = 500)
    private String subEn;

    @Column(name = "sub_ar", length = 500)
    private String subAr;

    @Column(name = "image_url", length = 1024)
    private String imageUrl;

    @Column(name = "price", nullable = false, precision = 19, scale = 2)
    private BigDecimal price = BigDecimal.ZERO;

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

    protected BottleEntity() {}

    public BottleEntity(String id, String titleEn, String titleAr, String capacityEn,
                        String variantEn, String variantAr, String subEn, String subAr,
                        String imageUrl, BigDecimal price, int stockQuantity, boolean isActive) {
        this.id = id;
        this.titleEn = titleEn;
        this.titleAr = titleAr;
        this.capacityEn = capacityEn;
        this.variantEn = variantEn;
        this.variantAr = variantAr;
        this.subEn = subEn;
        this.subAr = subAr;
        this.imageUrl = imageUrl;
        this.price = price != null ? price : BigDecimal.ZERO;
        this.stockQuantity = stockQuantity;
        this.isActive = isActive;
    }

    public void update(String titleEn, String titleAr, String capacityEn,
                       String variantEn, String variantAr, String subEn, String subAr,
                       String imageUrl, BigDecimal price, Integer stockQuantity, Boolean isActive) {
        this.titleEn = titleEn;
        this.titleAr = titleAr;
        this.capacityEn = capacityEn;
        this.variantEn = variantEn;
        this.variantAr = variantAr;
        this.subEn = subEn;
        this.subAr = subAr;
        this.imageUrl = imageUrl;
        if (price != null) this.price = price;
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
    public String getCapacityEn() { return capacityEn; }
    public String getVariantEn() { return variantEn; }
    public String getVariantAr() { return variantAr; }
    public String getSubEn() { return subEn; }
    public String getSubAr() { return subAr; }
    public String getImageUrl() { return imageUrl; }
    public BigDecimal getPrice() { return price; }
    public int getStockQuantity() { return stockQuantity; }
    public boolean isActive() { return isActive; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
