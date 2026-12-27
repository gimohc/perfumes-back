package com.ruml.ecommerce.core.perfume.entity.value;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

@Embeddable
public record BottleVolume(
    @Column(name = "milliliters", nullable = false) int milliliters
) {
    public BottleVolume {
        if (milliliters <= 0) {
            throw new IllegalArgumentException("Bottle volume must be strictly positive");
        }
    }
}
