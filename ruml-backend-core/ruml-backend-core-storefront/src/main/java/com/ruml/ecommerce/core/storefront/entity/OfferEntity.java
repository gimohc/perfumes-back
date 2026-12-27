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
import java.util.List;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "offers")
public class OfferEntity {

    @Id
    @Column(name = "id", nullable = false)
    private String id;

    @Column(name = "title_en", nullable = false)
    private String titleEn;

    @Column(name = "title_ar", nullable = false)
    private String titleAr;

    @Column(name = "subtitle_en", length = 500)
    private String subtitleEn;

    @Column(name = "subtitle_ar", length = 500)
    private String subtitleAr;

    @Column(name = "price", nullable = false, precision = 19, scale = 2)
    private BigDecimal price = BigDecimal.ZERO;

    @Column(name = "original_price", precision = 19, scale = 2)
    private BigDecimal originalPrice;

    @Column(name = "savings", precision = 19, scale = 2)
    private BigDecimal savings;

    @Column(name = "image_url", length = 1024)
    private String imageUrl;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "features_en", columnDefinition = "jsonb")
    private List<String> featuresEn;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "features_ar", columnDefinition = "jsonb")
    private List<String> featuresAr;

    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    protected OfferEntity() {}

    public OfferEntity(String id, String titleEn, String titleAr, String subtitleEn, String subtitleAr,
                       BigDecimal price, BigDecimal originalPrice, BigDecimal savings, String imageUrl,
                       List<String> featuresEn, List<String> featuresAr, boolean isActive) {
        this.id = id;
        this.titleEn = titleEn;
        this.titleAr = titleAr;
        this.subtitleEn = subtitleEn;
        this.subtitleAr = subtitleAr;
        this.price = price != null ? price : BigDecimal.ZERO;
        this.originalPrice = originalPrice;
        this.savings = savings;
        this.imageUrl = imageUrl;
        this.featuresEn = featuresEn;
        this.featuresAr = featuresAr;
        this.isActive = isActive;
    }

    public void update(String titleEn, String titleAr, String subtitleEn, String subtitleAr,
                       BigDecimal price, BigDecimal originalPrice, BigDecimal savings, String imageUrl,
                       List<String> featuresEn, List<String> featuresAr, Boolean isActive) {
        this.titleEn = titleEn;
        this.titleAr = titleAr;
        this.subtitleEn = subtitleEn;
        this.subtitleAr = subtitleAr;
        if (price != null) this.price = price;
        this.originalPrice = originalPrice;
        this.savings = savings;
        this.imageUrl = imageUrl;
        this.featuresEn = featuresEn;
        this.featuresAr = featuresAr;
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
    public String getSubtitleEn() { return subtitleEn; }
    public String getSubtitleAr() { return subtitleAr; }
    public BigDecimal getPrice() { return price; }
    public BigDecimal getOriginalPrice() { return originalPrice; }
    public BigDecimal getSavings() { return savings; }
    public String getImageUrl() { return imageUrl; }
    public List<String> getFeaturesEn() { return featuresEn; }
    public List<String> getFeaturesAr() { return featuresAr; }
    public boolean isActive() { return isActive; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
