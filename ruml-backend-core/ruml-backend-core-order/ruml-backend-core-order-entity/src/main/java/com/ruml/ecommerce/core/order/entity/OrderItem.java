package com.ruml.ecommerce.core.order.entity;

import jakarta.persistence.Embeddable;
import java.math.BigDecimal;

@Embeddable
public class OrderItem {

    public static final int MIN_QUANTITY = 1;
    public static final int MAX_QUANTITY = 1000;

    private String perfumeId;
    private int quantity;
    private BigDecimal unitPrice;
    private BigDecimal totalPrice;

    protected OrderItem() {
        // JPA requires default constructor
    }

    public OrderItem(String perfumeId, int quantity, BigDecimal unitPrice) {
        if (perfumeId == null || perfumeId.isBlank()) {
            throw new IllegalArgumentException("Perfume ID must not be blank");
        }
        if (quantity < MIN_QUANTITY || quantity > MAX_QUANTITY) {
            throw new IllegalArgumentException(
                    "Quantity must be between " + MIN_QUANTITY + " and " + MAX_QUANTITY);
        }
        if (unitPrice == null || unitPrice.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Unit price must be greater than zero");
        }
        this.perfumeId = perfumeId;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
        this.totalPrice = unitPrice.multiply(BigDecimal.valueOf(quantity));
    }

    public String getPerfumeId() {
        return perfumeId;
    }

    public int getQuantity() {
        return quantity;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public BigDecimal getTotalPrice() {
        return totalPrice;
    }
}
