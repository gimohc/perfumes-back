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
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public Long getVersion() { return version; }
}
