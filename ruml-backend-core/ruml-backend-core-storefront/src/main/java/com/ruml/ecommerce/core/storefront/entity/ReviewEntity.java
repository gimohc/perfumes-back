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
@Table(name = "reviews")
public class ReviewEntity {

    @Id
    @Column(name = "id", nullable = false)
    private String id;

    @Column(name = "perfume_id")
    private String perfumeId;

    @Column(name = "user_id")
    private String userId;

    @Column(name = "author_name", nullable = false)
    private String authorName;

    @Column(name = "author_ar")
    private String authorAr;

    @Column(name = "governorate_en")
    private String governorateEn;

    @Column(name = "governorate_ar")
    private String governorateAr;

    @Column(name = "rating", nullable = false)
    private int rating;

    @Column(name = "comment_en", nullable = false, columnDefinition = "text")
    private String commentEn;

    @Column(name = "comment_ar", columnDefinition = "text")
    private String commentAr;

    @Column(name = "signature_blend")
    private String signatureBlend;

    @Column(name = "verified", nullable = false)
    private boolean verified;

    @Column(name = "status", nullable = false, length = 50)
    private String status = "APPROVED";

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    protected ReviewEntity() {}

    public ReviewEntity(String id, String perfumeId, String authorName, String authorAr,
                        String governorateEn, String governorateAr, int rating,
                        String commentEn, String commentAr, String signatureBlend,
                        boolean verified, String status) {
        this(id, perfumeId, null, authorName, authorAr, governorateEn, governorateAr,
                rating, commentEn, commentAr, signatureBlend, verified, status);
    }

    public ReviewEntity(String id, String perfumeId, String userId, String authorName, String authorAr,
                        String governorateEn, String governorateAr, int rating,
                        String commentEn, String commentAr, String signatureBlend,
                        boolean verified, String status) {
        this.id = id;
        this.perfumeId = perfumeId;
        this.userId = userId;
        this.authorName = authorName;
        this.authorAr = authorAr;
        this.governorateEn = governorateEn;
        this.governorateAr = governorateAr;
        this.rating = rating;
        this.commentEn = commentEn;
        this.commentAr = commentAr;
        this.signatureBlend = signatureBlend;
        this.verified = verified;
        this.status = (status == null || status.isBlank()) ? "PENDING_MODERATION" : status;
    }

    public void moderate(String status, Boolean verified, Integer rating, String commentEn, String commentAr) {
        if (status != null && !status.isBlank()) this.status = status;
        if (verified != null) this.verified = verified;
        if (rating != null) this.rating = rating;
        if (commentEn != null) this.commentEn = commentEn;
        if (commentAr != null) this.commentAr = commentAr;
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
    public String getPerfumeId() { return perfumeId; }
    public String getUserId() { return userId; }
    public String getAuthorName() { return authorName; }
    public String getAuthorAr() { return authorAr; }
    public String getGovernorateEn() { return governorateEn; }
    public String getGovernorateAr() { return governorateAr; }
    public int getRating() { return rating; }
    public String getCommentEn() { return commentEn; }
    public String getCommentAr() { return commentAr; }
    public String getSignatureBlend() { return signatureBlend; }
    public boolean isVerified() { return verified; }
    public String getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
