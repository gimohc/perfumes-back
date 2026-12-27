package com.ruml.ecommerce.presentation.controller.main;

import com.ruml.ecommerce.core.order.port.PromoCodePort;
import com.ruml.ecommerce.core.shared.usecase.WelcomePromoIssuer;
import com.ruml.ecommerce.core.storefront.dao.PromoCodeRepository;
import com.ruml.ecommerce.core.storefront.dao.PromoRedemptionRepository;
import com.ruml.ecommerce.core.storefront.entity.PromoCodeEntity;
import com.ruml.ecommerce.core.storefront.entity.PromoRedemptionEntity;
import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class JpaPromoCodePortAdapter implements PromoCodePort, WelcomePromoIssuer {

    private static final String CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int CODE_RANDOM_LEN = 8;
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final BigDecimal WELCOME_PERCENT = new BigDecimal("10.00");
    private static final Duration WELCOME_TTL = Duration.ofDays(30);

    private final PromoCodeRepository promoCodeRepository;
    private final PromoRedemptionRepository promoRedemptionRepository;

    public JpaPromoCodePortAdapter(
            PromoCodeRepository promoCodeRepository,
            PromoRedemptionRepository promoRedemptionRepository) {
        this.promoCodeRepository = promoCodeRepository;
        this.promoRedemptionRepository = promoRedemptionRepository;
    }

    @Override
    public Optional<PromoCodeSnapshot> findByCodeIgnoreCase(String code) {
        return promoCodeRepository.findByCodeIgnoreCase(code).map(JpaPromoCodePortAdapter::toSnapshot);
    }

    @Override
    public Optional<PromoCodeSnapshot> findByCodeIgnoreCaseForUpdate(String code) {
        return promoCodeRepository.findByCodeIgnoreCaseForUpdate(code).map(JpaPromoCodePortAdapter::toSnapshot);
    }

    @Override
    public long countRedemptionsForUserOrEmail(String promoId, String userId, String email) {
        return promoRedemptionRepository.countByPromoIdAndUserIdOrEmailIgnoreCase(promoId, userId, email);
    }

    @Override
    public boolean incrementUsedCountAtomically(String promoId, Instant now) {
        return promoCodeRepository.incrementUsedCountAtomically(promoId, now) == 1;
    }

    @Override
    public void recordRedemption(
            String promoId,
            String orderId,
            String userId,
            String email,
            BigDecimal discountAmount,
            Instant redeemedAt) {
        PromoRedemptionEntity entity = new PromoRedemptionEntity(
                UUID.randomUUID().toString(),
                promoId,
                orderId,
                userId,
                email,
                discountAmount,
                redeemedAt);
        promoRedemptionRepository.save(entity);
    }

    @Override
    @Transactional
    public Optional<String> issueWelcomePromo(String email, String locale) {
        if (email == null || email.isBlank()) {
            return Optional.empty();
        }
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        Optional<PromoCodeEntity> existing =
                promoCodeRepository.findFirstByIssuedToEmailIgnoreCaseOrderByCreatedAtDesc(normalizedEmail);
        if (existing.isPresent()) {
            return Optional.of(existing.get().getCode());
        }

        String code = generateUniqueCode();
        Instant now = Instant.now();
        boolean isAr = locale != null && locale.trim().toLowerCase(Locale.ROOT).startsWith("ar");
        String description = isAr
                ? "خصم ترحيبي 10% للاستخدام مرة واحدة"
                : "Welcome 10% OFF single-use code";

        PromoCodeEntity entity = new PromoCodeEntity(
                UUID.randomUUID().toString(),
                code,
                DiscountType.PERCENTAGE.name(),
                WELCOME_PERCENT,
                BigDecimal.ZERO,
                1,
                1,
                now,
                now.plus(WELCOME_TTL),
                true,
                false,
                description,
                normalizedEmail);
        PromoCodeEntity saved = promoCodeRepository.save(entity);
        return Optional.of(saved.getCode());
    }

    private String generateUniqueCode() {
        for (int attempt = 0; attempt < 10; attempt++) {
            StringBuilder sb = new StringBuilder("WELCOME-");
            for (int i = 0; i < CODE_RANDOM_LEN; i++) {
                sb.append(CODE_ALPHABET.charAt(RANDOM.nextInt(CODE_ALPHABET.length())));
            }
            String candidate = sb.toString();
            if (!promoCodeRepository.existsByCodeIgnoreCase(candidate)) {
                return candidate;
            }
        }
        return "WELCOME-" + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase(Locale.ROOT);
    }

    private static PromoCodeSnapshot toSnapshot(PromoCodeEntity e) {
        return new PromoCodeSnapshot(
                e.getId(),
                e.getCode(),
                DiscountType.valueOf(e.getDiscountType().trim().toUpperCase(Locale.ROOT)),
                e.getValue(),
                e.getMinOrderJod(),
                e.getMaxUses(),
                e.getUsedCount(),
                e.getPerUserLimit(),
                e.getStartsAt(),
                e.getExpiresAt(),
                e.isActive(),
                e.isStackable());
    }
}
