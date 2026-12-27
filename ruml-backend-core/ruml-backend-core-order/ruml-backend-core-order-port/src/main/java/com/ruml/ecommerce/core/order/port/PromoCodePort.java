package com.ruml.ecommerce.core.order.port;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

public interface PromoCodePort {

    Optional<PromoCodeSnapshot> findByCodeIgnoreCase(String code);

    Optional<PromoCodeSnapshot> findByCodeIgnoreCaseForUpdate(String code);

    long countRedemptionsForUserOrEmail(String promoId, String userId, String email);

    boolean incrementUsedCountAtomically(String promoId, Instant now);

    void recordRedemption(
            String promoId,
            String orderId,
            String userId,
            String email,
            BigDecimal discountAmount,
            Instant redeemedAt);

    enum DiscountType {
        PERCENTAGE,
        FIXED
    }

    record PromoCodeSnapshot(
            String id,
            String code,
            DiscountType discountType,
            BigDecimal value,
            BigDecimal minOrderJod,
            Integer maxUses,
            int usedCount,
            Integer perUserLimit,
            Instant startsAt,
            Instant expiresAt,
            boolean isActive,
            boolean stackable
    ) {}
}
