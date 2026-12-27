package com.ruml.ecommerce.core.b2b.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.math.BigDecimal;
import java.time.Instant;

@Embeddable
public record NegotiatedTerms(
    @Column(name = "custom_price", precision = 19, scale = 2) BigDecimal customPrice,
    @Column(name = "min_order_quantity") int minOrderQuantity,
    @Column(name = "expiration_date") Instant expirationDate
) {}
