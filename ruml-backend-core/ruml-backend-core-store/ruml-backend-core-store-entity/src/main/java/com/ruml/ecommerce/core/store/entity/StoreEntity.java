package com.ruml.ecommerce.core.store.entity;

import com.ruml.ecommerce.core.shared.entity.Entity;
import com.ruml.ecommerce.core.store.identity.StoreId;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;

@jakarta.persistence.Entity
@Table(name = "stores")
public class StoreEntity implements Entity<StoreId> {
    
    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "id"))
    private StoreId id;

    @Column(name = "currency", nullable = false, length = 10)
    private String currency;

    @Column(name = "minimum_order_quantity", nullable = false)
    private int minimumOrderQuantity;

    @Column(name = "free_shipping_threshold", precision = 19, scale = 2)
    private java.math.BigDecimal freeShippingThreshold;

    @Column(name = "contact_email")
    private String contactEmail;

    @Column(name = "contact_phone", length = 50)
    private String contactPhone;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    protected StoreEntity() {
        // JPA requires default constructor
    }

    public StoreEntity(StoreId id, String currency, int minimumOrderQuantity, java.math.BigDecimal freeShippingThreshold, String contactEmail, String contactPhone) {
        this.id = id;
        this.currency = currency;
        this.minimumOrderQuantity = minimumOrderQuantity;
        this.freeShippingThreshold = freeShippingThreshold;
        this.contactEmail = contactEmail;
        this.contactPhone = contactPhone;
    }

    @Override
    public StoreId getId() {
        return id;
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

    public String getCurrency() { return currency; }
    public int getMinimumOrderQuantity() { return minimumOrderQuantity; }
    public java.math.BigDecimal getFreeShippingThreshold() { return freeShippingThreshold; }
    public String getContactEmail() { return contactEmail; }
    public String getContactPhone() { return contactPhone; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public Long getVersion() { return version; }

    public void updateSettings(String currency, int minimumOrderQuantity, java.math.BigDecimal freeShippingThreshold, String contactEmail, String contactPhone) {
        this.currency = currency;
        this.minimumOrderQuantity = minimumOrderQuantity;
        this.freeShippingThreshold = freeShippingThreshold;
        this.contactEmail = contactEmail;
        this.contactPhone = contactPhone;
    }
}
