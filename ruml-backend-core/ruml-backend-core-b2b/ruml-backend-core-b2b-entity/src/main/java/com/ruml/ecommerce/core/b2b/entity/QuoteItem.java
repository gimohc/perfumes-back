package com.ruml.ecommerce.core.b2b.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

@Embeddable
public record QuoteItem(
    @Column(name = "perfume_name", nullable = false) String perfumeName,
    @Column(name = "requested_quantity", nullable = false) int requestedQuantity
) {
    public QuoteItem {
        if (requestedQuantity <= 0) {
            throw new IllegalArgumentException("Quantity must be strictly positive");
        }
    }
}
