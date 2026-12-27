package com.ruml.ecommerce.core.inventory.entity;

import com.ruml.ecommerce.core.shared.entity.Entity;
import com.ruml.ecommerce.core.shared.exception.DomainException;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;

@jakarta.persistence.Entity
@Table(name = "inventory_items")
public class InventoryItemEntity implements Entity<InventoryItemId> {

    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "id"))
    private InventoryItemId id;

    @Column(name = "perfume_id", nullable = false, unique = true)
    private String perfumeId;

    @Column(name = "total_stock", nullable = false)
    private int totalStock;

    @Column(name = "reserved_stock", nullable = false)
    private int reservedStock;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    protected InventoryItemEntity() {}

    public InventoryItemEntity(InventoryItemId id, String perfumeId, StockQuantity initialStock) {
        this.id = id;
        this.perfumeId = perfumeId;
        this.totalStock = initialStock.amount();
        this.reservedStock = 0;
    }

    @Override
    public InventoryItemId getId() {
        return id;
    }

    public void reserve(int quantity) {
        if (quantity <= 0) {
            throw new DomainException("INVALID_QUANTITY", "Reservation quantity must be strictly positive");
        }
        if ((totalStock - reservedStock) < quantity) {
            throw new DomainException("OUT_OF_STOCK", "Not enough stock available to reserve");
        }
        this.reservedStock += quantity;
    }

    public void releaseReservation(int quantity) {
        if (quantity <= 0) {
            throw new DomainException("INVALID_QUANTITY", "Release quantity must be strictly positive");
        }
        if (this.reservedStock < quantity) {
            throw new DomainException("INVALID_RELEASE", "Cannot release more stock than is reserved");
        }
        this.reservedStock -= quantity;
    }

    public void deduct(int quantity) {
        if (quantity <= 0) {
            throw new DomainException("INVALID_QUANTITY", "Deduction quantity must be strictly positive");
        }
        if (this.reservedStock < quantity) {
            throw new DomainException("INVALID_DEDUCTION", "Cannot deduct unreserved stock. Must reserve first.");
        }
        this.totalStock -= quantity;
        this.reservedStock -= quantity;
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

    // Getters
    public String getPerfumeId() { return perfumeId; }
    public int getTotalStock() { return totalStock; }
    public int getReservedStock() { return reservedStock; }
    public int getAvailableStock() { return totalStock - reservedStock; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public Long getVersion() { return version; }
}
