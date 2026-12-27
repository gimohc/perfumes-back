package com.ruml.ecommerce.core.perfume.entity;

import com.ruml.ecommerce.core.shared.entity.Entity;
import com.ruml.ecommerce.core.perfume.identity.PerfumeId;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.ruml.ecommerce.core.perfume.entity.value.BottleVolume;
import com.ruml.ecommerce.core.perfume.entity.value.Concentration;
import com.ruml.ecommerce.core.perfume.entity.value.ScentProfile;
import com.ruml.ecommerce.core.shared.exception.DomainException;

@jakarta.persistence.Entity
@Table(name = "perfumes")
public class PerfumeEntity implements Entity<PerfumeId> {
    
    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "id"))
    private PerfumeId id;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "price", nullable = false, precision = 19, scale = 2)
    private BigDecimal price;
    
    @Embedded
    private ScentProfile scentProfile;
    
    @Embedded
    private BottleVolume volume;
    
    @Enumerated(EnumType.STRING)
    @Column(name = "concentration", nullable = false, length = 50)
    private Concentration concentration;

    @Column(name = "stock_quantity", nullable = false)
    private int stockQuantity;

    @Column(name = "title_en")
    private String titleEn;

    @Column(name = "title_ar")
    private String titleAr;

    @Column(name = "subtitle_en", length = 500)
    private String subtitleEn;

    @Column(name = "subtitle_ar", length = 500)
    private String subtitleAr;

    @Column(name = "family", length = 100)
    private String family;

    @Column(name = "image_url", length = 1024)
    private String imageUrl;

    @Column(name = "longevity", length = 100)
    private String longevity;

    @Column(name = "sillage", length = 100)
    private String sillage;

    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

    @Column(name = "rating", nullable = false, precision = 3, scale = 2)
    private BigDecimal rating = BigDecimal.ZERO;

    @Column(name = "review_count", nullable = false)
    private int reviewCount = 0;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "bottle_prices", columnDefinition = "jsonb")
    private Map<String, BigDecimal> bottlePrices;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    protected PerfumeEntity() {
        // JPA requires default constructor
    }

    public PerfumeEntity(PerfumeId id, String name, BigDecimal price, ScentProfile scentProfile, BottleVolume volume, Concentration concentration, int initialStock) {
        this.id = id;
        this.name = name;
        this.price = price;
        this.scentProfile = scentProfile;
        this.volume = volume;
        this.concentration = concentration;
        this.stockQuantity = initialStock;
    }

    @Override
    public PerfumeId getId() {
        return id;
    }

    public void allocateStock(int quantity) {
        if (quantity <= 0) {
            throw new DomainException("INVALID_ALLOCATION", "Quantity must be positive");
        }
        if (this.stockQuantity < quantity) {
            throw new DomainException("OUT_OF_STOCK", "Not enough stock to allocate " + quantity + " units");
        }
        this.stockQuantity -= quantity;
    }

    public void restock(int quantity) {
        if (quantity <= 0) {
            throw new DomainException("INVALID_RESTOCK", "Quantity must be positive");
        }
        this.stockQuantity += quantity;
    }

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        if (this.createdAt == null) {
            this.createdAt = now;
        }
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }

    // Getters for internal/repository use
    public String getName() { return name; }
    public BigDecimal getPrice() { return price; }
    public ScentProfile getScentProfile() { return scentProfile; }
    public BottleVolume getVolume() { return volume; }
    public Concentration getConcentration() { return concentration; }
    public int getStockQuantity() { return stockQuantity; }
    public String getTitleEn() { return titleEn != null ? titleEn : name; }
    public String getTitleAr() { return titleAr; }
    public String getSubtitleEn() { return subtitleEn; }
    public String getSubtitleAr() { return subtitleAr; }
    public String getFamily() { return family; }
    public String getImageUrl() { return imageUrl; }
    public String getLongevity() { return longevity; }
    public String getSillage() { return sillage; }
    public boolean isActive() { return isActive; }
    public BigDecimal getRating() { return rating != null ? rating : BigDecimal.ZERO; }
    public int getReviewCount() { return reviewCount; }
    public Map<String, BigDecimal> getBottlePrices() { return bottlePrices; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public Long getVersion() { return version; }

    public void updateDetails(
            String name,
            BigDecimal price,
            ScentProfile scentProfile,
            BottleVolume volume,
            Concentration concentration,
            int stockQuantity,
            String titleEn,
            String titleAr,
            String subtitleEn,
            String subtitleAr,
            String family,
            String imageUrl,
            String longevity,
            String sillage,
            Boolean isActive,
            Map<String, BigDecimal> bottlePrices) {
        this.name = name;
        this.price = price;
        this.scentProfile = scentProfile;
        this.volume = volume;
        this.concentration = concentration;
        this.stockQuantity = stockQuantity;
        this.titleEn = titleEn;
        this.titleAr = titleAr;
        this.subtitleEn = subtitleEn;
        this.subtitleAr = subtitleAr;
        this.family = family;
        this.imageUrl = imageUrl;
        this.longevity = longevity;
        this.sillage = sillage;
        if (isActive != null) {
            this.isActive = isActive;
        }
        this.bottlePrices = bottlePrices;
    }

    public void updateRatingStats(BigDecimal rating, int reviewCount) {
        this.rating = rating != null ? rating : BigDecimal.ZERO;
        this.reviewCount = Math.max(0, reviewCount);
    }

    public void setActive(boolean active) {
        this.isActive = active;
    }
}
