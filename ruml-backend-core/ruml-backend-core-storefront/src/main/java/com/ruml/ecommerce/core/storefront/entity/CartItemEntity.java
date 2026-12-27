package com.ruml.ecommerce.core.storefront.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "cart_items")
public class CartItemEntity {

    @Id
    @Column(name = "id", nullable = false)
    private String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cart_id", nullable = false)
    private CartEntity cart;

    @Column(name = "item_type", nullable = false, length = 50)
    private String itemType = "PERFUME";

    @Column(name = "item_id", nullable = false)
    private String itemId;

    @Column(name = "title")
    private String title;

    @Column(name = "image_url", length = 1024)
    private String imageUrl;

    @Column(name = "quantity", nullable = false)
    private int quantity;

    @Column(name = "unit_price", nullable = false, precision = 19, scale = 2)
    private BigDecimal unitPrice;

    @Column(name = "bottle_id")
    private String bottleId;

    @Column(name = "engraving")
    private String engraving;

    @Column(name = "decoration_type", length = 100)
    private String decorationType;

    @Column(name = "custom_logo_url", length = 1024)
    private String customLogoUrl;

    @Column(name = "back_image_url", length = 1024)
    private String backImageUrl;

    @Column(name = "hole_position", length = 50)
    private String holePosition;

    @Column(name = "moq", nullable = false)
    private int moq = 1;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "metadata", columnDefinition = "jsonb")
    private Map<String, Object> metadata;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected CartItemEntity() {}

    public CartItemEntity(String id, String itemType, String itemId, String title, String imageUrl,
                          int quantity, BigDecimal unitPrice, String bottleId, String engraving,
                          String decorationType, String customLogoUrl, String backImageUrl,
                          String holePosition, int moq, Map<String, Object> metadata) {
        this.id = id;
        this.itemType = (itemType == null || itemType.isBlank()) ? "PERFUME" : itemType;
        this.itemId = itemId;
        this.title = title;
        this.imageUrl = imageUrl;
        this.quantity = quantity;
        this.unitPrice = unitPrice != null ? unitPrice : BigDecimal.ZERO;
        this.bottleId = bottleId;
        this.engraving = engraving;
        this.decorationType = decorationType;
        this.customLogoUrl = customLogoUrl;
        this.backImageUrl = backImageUrl;
        this.holePosition = holePosition;
        this.moq = moq > 0 ? moq : 1;
        this.metadata = metadata;
    }

    void attachCart(CartEntity cart) {
        this.cart = cart;
    }

    public void addQuantity(int delta) {
        this.quantity += delta;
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
    public String getItemType() { return itemType; }
    public String getItemId() { return itemId; }
    public String getTitle() { return title; }
    public String getImageUrl() { return imageUrl; }
    public int getQuantity() { return quantity; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public String getBottleId() { return bottleId; }
    public String getEngraving() { return engraving; }
    public String getDecorationType() { return decorationType; }
    public String getCustomLogoUrl() { return customLogoUrl; }
    public String getBackImageUrl() { return backImageUrl; }
    public String getHolePosition() { return holePosition; }
    public int getMoq() { return moq; }
    public Map<String, Object> getMetadata() { return metadata; }
}
