package com.ruml.ecommerce.core.storefront.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;

@Entity
@Table(name = "scent_notes")
public class ScentNoteEntity {

    @Id
    @Column(name = "id", nullable = false)
    private String id;

    @Column(name = "name_en", nullable = false)
    private String nameEn;

    @Column(name = "name_ar", nullable = false)
    private String nameAr;

    @Column(name = "category", nullable = false, length = 50)
    private String category;

    @Column(name = "family", nullable = false, length = 100)
    private String family;

    @Column(name = "description_en", columnDefinition = "text")
    private String descriptionEn;

    @Column(name = "description_ar", columnDefinition = "text")
    private String descriptionAr;

    @Column(name = "intensity", nullable = false)
    private int intensity = 5;

    @Column(name = "warmth", nullable = false)
    private int warmth = 5;

    @Column(name = "sweetness", nullable = false)
    private int sweetness = 5;

    @Column(name = "longevity", nullable = false)
    private int longevity = 5;

    @Column(name = "image_url", length = 1024)
    private String imageUrl;

    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    protected ScentNoteEntity() {}

    public ScentNoteEntity(String id, String nameEn, String nameAr, String category, String family,
                           String descriptionEn, String descriptionAr, int intensity, int warmth,
                           int sweetness, int longevity, String imageUrl, boolean isActive) {
        this.id = id;
        this.nameEn = nameEn;
        this.nameAr = nameAr;
        this.category = category;
        this.family = family;
        this.descriptionEn = descriptionEn;
        this.descriptionAr = descriptionAr;
        this.intensity = intensity;
        this.warmth = warmth;
        this.sweetness = sweetness;
        this.longevity = longevity;
        this.imageUrl = imageUrl;
        this.isActive = isActive;
    }

    public void update(String nameEn, String nameAr, String category, String family,
                       String descriptionEn, String descriptionAr, Integer intensity, Integer warmth,
                       Integer sweetness, Integer longevity, String imageUrl, Boolean isActive) {
        this.nameEn = nameEn;
        this.nameAr = nameAr;
        this.category = category;
        this.family = family;
        this.descriptionEn = descriptionEn;
        this.descriptionAr = descriptionAr;
        if (intensity != null) this.intensity = intensity;
        if (warmth != null) this.warmth = warmth;
        if (sweetness != null) this.sweetness = sweetness;
        if (longevity != null) this.longevity = longevity;
        this.imageUrl = imageUrl;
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
    public String getNameEn() { return nameEn; }
    public String getNameAr() { return nameAr; }
    public String getCategory() { return category; }
    public String getFamily() { return family; }
    public String getDescriptionEn() { return descriptionEn; }
    public String getDescriptionAr() { return descriptionAr; }
    public int getIntensity() { return intensity; }
    public int getWarmth() { return warmth; }
    public int getSweetness() { return sweetness; }
    public int getLongevity() { return longevity; }
    public String getImageUrl() { return imageUrl; }
    public boolean isActive() { return isActive; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
