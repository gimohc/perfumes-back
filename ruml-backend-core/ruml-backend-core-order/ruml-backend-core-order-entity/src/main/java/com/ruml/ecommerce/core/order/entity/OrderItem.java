package com.ruml.ecommerce.core.order.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "order_items")
public class OrderItem {

    public static final int MIN_QUANTITY = 1;
    public static final int MAX_QUANTITY = 1000;

    @Id
    @Column(name = "id", nullable = false)
    private String id;

    @Column(name = "perfume_id")
    private String perfumeId;

    @Column(name = "variant_id")
    private String variantId;

    @Column(name = "car_freshener_id")
    private String carFreshenerId;

    @Column(name = "offer_id")
    private String offerId;

    @Column(name = "sku", length = 128)
    private String sku;

    @Column(name = "quantity", nullable = false)
    private int quantity;

    @Column(name = "unit_price", nullable = false, precision = 19, scale = 2)
    private BigDecimal unitPrice;

    @Column(name = "total_price", nullable = false, precision = 19, scale = 2)
    private BigDecimal totalPrice;

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @JoinColumn(name = "order_item_id", nullable = false)
    private List<OrderItemCustomization> customizations = new ArrayList<>();

    protected OrderItem() {
        // JPA requires default constructor
    }

    public OrderItem(String perfumeId, int quantity, BigDecimal unitPrice) {
        this(perfumeId, null, null, null, null, quantity, unitPrice, null);
    }

    public OrderItem(
            String perfumeId,
            String variantId,
            String carFreshenerId,
            String offerId,
            String sku,
            int quantity,
            BigDecimal unitPrice,
            OrderItemCustomization customization) {
        if (isBlank(perfumeId) && isBlank(variantId) && isBlank(carFreshenerId) && isBlank(offerId)) {
            throw new IllegalArgumentException(
                    "Order item must reference a perfume, variant, car freshener, or offer");
        }
        if (quantity < MIN_QUANTITY || quantity > MAX_QUANTITY) {
            throw new IllegalArgumentException(
                    "Quantity must be between " + MIN_QUANTITY + " and " + MAX_QUANTITY);
        }
        if (unitPrice == null || unitPrice.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Unit price must be greater than zero");
        }
        this.id = UUID.randomUUID().toString();
        this.perfumeId = normalize(perfumeId);
        this.variantId = normalize(variantId);
        this.carFreshenerId = normalize(carFreshenerId);
        this.offerId = normalize(offerId);
        this.sku = normalize(sku);
        this.quantity = quantity;
        this.unitPrice = unitPrice.setScale(2, RoundingMode.HALF_UP);
        this.totalPrice = this.unitPrice.multiply(BigDecimal.valueOf(quantity)).setScale(2, RoundingMode.HALF_UP);
        if (customization != null && !customization.isEmpty()) {
            this.customizations.add(customization);
        }
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    private static String normalize(String s) {
        return isBlank(s) ? null : s.trim();
    }

    public String getId() { return id; }
    public String getPerfumeId() { return perfumeId; }
    public String getVariantId() { return variantId; }
    public String getCarFreshenerId() { return carFreshenerId; }
    public String getOfferId() { return offerId; }
    public String getSku() { return sku; }
    public int getQuantity() { return quantity; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public BigDecimal getTotalPrice() { return totalPrice; }

    public OrderItemCustomization getCustomization() {
        return customizations.isEmpty() ? null : customizations.get(0);
    }
}
