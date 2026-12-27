package com.ruml.ecommerce.core.perfume.entity;

import com.ruml.ecommerce.core.perfume.entity.value.StockStatus;
import com.ruml.ecommerce.core.shared.exception.DomainException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;

@Entity
@Table(name = "product_variants")
public class ProductVariantEntity {

    @Id
    @Column(name = "id", nullable = false)
    private String id;

    @Column(name = "perfume_id", nullable = false)
    private String perfumeId;

    @Column(name = "bottle_id", nullable = false)
    private String bottleId;

    @Column(name = "sku", nullable = false, unique = true, length = 128)
    private String sku;

    @Column(name = "volume_ml", nullable = false)
    private int volumeMl;

    @Column(name = "price_jod", nullable = false, precision = 19, scale = 2)
    private BigDecimal priceJod;

    @Column(name = "stock_quantity", nullable = false)
    private int stockQuantity;

    @Column(name = "reserved_quantity", nullable = false)
    private int reservedQuantity;

    @Column(name = "low_stock_threshold", nullable = false)
    private int lowStockThreshold = 5;

    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    protected ProductVariantEntity() {
        // JPA requires default constructor
    }

    public ProductVariantEntity(
            String id,
            String perfumeId,
            String bottleId,
            String sku,
            int volumeMl,
            BigDecimal priceJod,
            int stockQuantity,
            int reservedQuantity,
            int lowStockThreshold,
            boolean isActive) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Variant ID must not be blank");
        }
        if (perfumeId == null || perfumeId.isBlank()) {
            throw new IllegalArgumentException("Perfume ID must not be blank");
        }
        if (bottleId == null || bottleId.isBlank()) {
            throw new IllegalArgumentException("Bottle ID must not be blank");
        }
        if (sku == null || sku.isBlank()) {
            throw new IllegalArgumentException("SKU must not be blank");
        }
        if (volumeMl <= 0) {
            throw new IllegalArgumentException("Volume must be positive");
        }
        if (priceJod == null || priceJod.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Price must not be negative");
        }
        if (stockQuantity < 0) {
            throw new IllegalArgumentException("Stock quantity must not be negative");
        }
        if (reservedQuantity < 0 || reservedQuantity > stockQuantity) {
            throw new IllegalArgumentException("Reserved quantity must be between 0 and stock quantity");
        }
        this.id = id;
        this.perfumeId = perfumeId;
        this.bottleId = bottleId;
        this.sku = sku;
        this.volumeMl = volumeMl;
        this.priceJod = priceJod;
        this.stockQuantity = stockQuantity;
        this.reservedQuantity = reservedQuantity;
        this.lowStockThreshold = Math.max(0, lowStockThreshold);
        this.isActive = isActive;
    }

    public void reserve(int quantity) {
        if (quantity <= 0) {
            throw new DomainException("INVALID_QUANTITY", "Reservation quantity must be strictly positive");
        }
        if (getAvailableStock() < quantity) {
            throw new DomainException(
                    "OUT_OF_STOCK",
                    "Insufficient stock for " + sku + " (available: " + getAvailableStock() + ", requested: " + quantity + ")");
        }
        this.reservedQuantity += quantity;
    }

    public void deduct(int quantity) {
        if (quantity <= 0) {
            throw new DomainException("INVALID_QUANTITY", "Deduction quantity must be strictly positive");
        }
        if (this.reservedQuantity < quantity) {
            throw new DomainException("INVALID_DEDUCTION", "Cannot deduct more stock than is reserved for " + sku);
        }
        this.stockQuantity -= quantity;
        this.reservedQuantity -= quantity;
    }

    public void release(int quantity) {
        if (quantity <= 0) {
            throw new DomainException("INVALID_QUANTITY", "Release quantity must be strictly positive");
        }
        if (this.reservedQuantity < quantity) {
            throw new DomainException("INVALID_RELEASE", "Cannot release more stock than is reserved for " + sku);
        }
        this.reservedQuantity -= quantity;
    }

    public void adjustStock(int delta) {
        if (delta == 0) {
            throw new DomainException("INVALID_QUANTITY", "Adjustment delta must be non-zero");
        }
        int nextStock = this.stockQuantity + delta;
        if (nextStock < 0) {
            throw new DomainException("INVALID_STOCK_ADJUSTMENT", "Stock quantity cannot be negative for " + sku);
        }
        if (nextStock < this.reservedQuantity) {
            throw new DomainException(
                    "INVALID_STOCK_ADJUSTMENT",
                    "Cannot reduce stock below reserved quantity (" + this.reservedQuantity + ") for " + sku);
        }
        this.stockQuantity = nextStock;
    }

    public int getAvailableStock() {
        return Math.max(0, stockQuantity - reservedQuantity);
    }

    public StockStatus getStockStatus() {
        return StockStatus.compute(getAvailableStock(), lowStockThreshold);
    }

    public String getId() { return id; }
    public String getPerfumeId() { return perfumeId; }
    public String getBottleId() { return bottleId; }
    public String getSku() { return sku; }
    public int getVolumeMl() { return volumeMl; }
    public BigDecimal getPriceJod() { return priceJod; }
    public int getStockQuantity() { return stockQuantity; }
    public int getReservedQuantity() { return reservedQuantity; }
    public int getLowStockThreshold() { return lowStockThreshold; }
    public boolean isActive() { return isActive; }
    public Long getVersion() { return version; }
}
