package com.ruml.ecommerce.core.order.port;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface OrderCatalogPort {
    Optional<CarFreshenerSnapshot> findCarFreshenerById(String id);
    Optional<OfferSnapshot> findOfferById(String id);
    boolean bottleExists(String bottleId);

    default Optional<StorePricingSnapshot> findDefaultStorePricing() {
        return Optional.empty();
    }

    record StorePricingSnapshot(
            String currency,
            BigDecimal freeShippingThreshold,
            Map<String, Object> deliveryFees,
            BigDecimal taxRate,
            boolean taxInclusive,
            BigDecimal usdExchangeRate
    ) {}

    record CarFreshenerSnapshot(
            String id,
            BigDecimal price,
            int moq,
            int stockQuantity,
            boolean isActive
    ) {}

    record OfferItemSnapshot(
            String variantId,
            int quantity
    ) {}

    record OfferSnapshot(
            String id,
            BigDecimal price,
            boolean isActive,
            List<OfferItemSnapshot> items
    ) {}
}
