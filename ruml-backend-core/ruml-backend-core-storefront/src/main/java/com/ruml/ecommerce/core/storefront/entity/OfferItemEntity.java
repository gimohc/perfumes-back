package com.ruml.ecommerce.core.storefront.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;

@Entity
@Table(name = "offer_items")
@IdClass(OfferItemId.class)
public class OfferItemEntity {

    @Id
    @Column(name = "offer_id", nullable = false)
    private String offerId;

    @Id
    @Column(name = "variant_id", nullable = false)
    private String variantId;

    @Column(name = "quantity", nullable = false)
    private int quantity;

    protected OfferItemEntity() {}

    public OfferItemEntity(String offerId, String variantId, int quantity) {
        if (offerId == null || offerId.isBlank()) {
            throw new IllegalArgumentException("Offer ID must not be blank");
        }
        if (variantId == null || variantId.isBlank()) {
            throw new IllegalArgumentException("Variant ID must not be blank");
        }
        if (quantity <= 0) {
            throw new IllegalArgumentException("Offer item quantity must be positive");
        }
        this.offerId = offerId;
        this.variantId = variantId;
        this.quantity = quantity;
    }

    public String getOfferId() { return offerId; }
    public String getVariantId() { return variantId; }
    public int getQuantity() { return quantity; }
}
