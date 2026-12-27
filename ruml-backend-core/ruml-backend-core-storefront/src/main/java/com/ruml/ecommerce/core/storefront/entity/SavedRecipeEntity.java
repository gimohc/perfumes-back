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
@Table(name = "saved_recipes")
public class SavedRecipeEntity {

    @Id
    @Column(name = "id", nullable = false)
    private String id;

    @Column(name = "user_id", nullable = false)
    private String userId;

    @Column(name = "name_en", nullable = false)
    private String nameEn;

    @Column(name = "name_ar")
    private String nameAr;

    @Column(name = "top_notes_en", length = 500)
    private String topNotesEn;

    @Column(name = "top_notes_ar", length = 500)
    private String topNotesAr;

    @Column(name = "heart_notes_en", length = 500)
    private String heartNotesEn;

    @Column(name = "heart_notes_ar", length = 500)
    private String heartNotesAr;

    @Column(name = "base_notes_en", length = 500)
    private String baseNotesEn;

    @Column(name = "base_notes_ar", length = 500)
    private String baseNotesAr;

    @Column(name = "bottle_id")
    private String bottleId;

    @Column(name = "bottle_name_en")
    private String bottleNameEn;

    @Column(name = "bottle_name_ar")
    private String bottleNameAr;

    @Column(name = "engraving")
    private String engraving;

    @Column(name = "price", nullable = false, precision = 19, scale = 2)
    private BigDecimal price = BigDecimal.ZERO;

    @Column(name = "harmony_score", nullable = false)
    private int harmonyScore;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    protected SavedRecipeEntity() {}

    public SavedRecipeEntity(String id, String userId, String nameEn, String nameAr,
                             String topNotesEn, String topNotesAr, String heartNotesEn, String heartNotesAr,
                             String baseNotesEn, String baseNotesAr, String bottleId, String bottleNameEn,
                             String bottleNameAr, String engraving, BigDecimal price, int harmonyScore) {
        this.id = id;
        this.userId = userId;
        this.nameEn = nameEn;
        this.nameAr = nameAr;
        this.topNotesEn = topNotesEn;
        this.topNotesAr = topNotesAr;
        this.heartNotesEn = heartNotesEn;
        this.heartNotesAr = heartNotesAr;
        this.baseNotesEn = baseNotesEn;
        this.baseNotesAr = baseNotesAr;
        this.bottleId = bottleId;
        this.bottleNameEn = bottleNameEn;
        this.bottleNameAr = bottleNameAr;
        this.engraving = engraving;
        this.price = price != null ? price : BigDecimal.ZERO;
        this.harmonyScore = harmonyScore;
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
    public String getUserId() { return userId; }
    public String getNameEn() { return nameEn; }
    public String getNameAr() { return nameAr; }
    public String getTopNotesEn() { return topNotesEn; }
    public String getTopNotesAr() { return topNotesAr; }
    public String getHeartNotesEn() { return heartNotesEn; }
    public String getHeartNotesAr() { return heartNotesAr; }
    public String getBaseNotesEn() { return baseNotesEn; }
    public String getBaseNotesAr() { return baseNotesAr; }
    public String getBottleId() { return bottleId; }
    public String getBottleNameEn() { return bottleNameEn; }
    public String getBottleNameAr() { return bottleNameAr; }
    public String getEngraving() { return engraving; }
    public BigDecimal getPrice() { return price; }
    public int getHarmonyScore() { return harmonyScore; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
