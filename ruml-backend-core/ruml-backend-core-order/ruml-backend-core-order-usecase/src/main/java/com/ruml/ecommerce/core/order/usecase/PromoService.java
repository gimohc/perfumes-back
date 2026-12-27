package com.ruml.ecommerce.core.order.usecase;

import com.ruml.ecommerce.core.order.entity.OrderEntity;
import com.ruml.ecommerce.core.order.port.PromoCodePort;
import com.ruml.ecommerce.core.order.port.PromoCodePort.DiscountType;
import com.ruml.ecommerce.core.order.port.PromoCodePort.PromoCodeSnapshot;
import com.ruml.ecommerce.core.shared.exception.DomainException;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContext;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContextHolder;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.Locale;

public class PromoService {

    private final PromoCodePort promoCodePort;

    public PromoService(PromoCodePort promoCodePort) {
        this.promoCodePort = promoCodePort;
    }

    public record PromoCalculation(
            String promoId,
            String code,
            DiscountType discountType,
            BigDecimal value,
            BigDecimal discountAmount,
            BigDecimal discountedSubtotal,
            boolean stackable
    ) {}

    public PromoCalculation validateAndCalculate(
            String rawCode,
            BigDecimal subtotal,
            String userId,
            String email) {
        return validateAndCalculateInternal(rawCode, subtotal, userId, email, false);
    }

    public PromoCalculation validateAndCalculateForUpdate(
            String rawCode,
            BigDecimal subtotal,
            String userId,
            String email) {
        return validateAndCalculateInternal(rawCode, subtotal, userId, email, true);
    }

    private PromoCalculation validateAndCalculateInternal(
            String rawCode,
            BigDecimal subtotal,
            String userId,
            String email,
            boolean lockForUpdate) {
        Locale locale = currentLocale();
        String code = normalizeAndRejectStacking(rawCode, locale);
        BigDecimal safeSubtotal = subtotal == null
                ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : OrderEntity.roundMoney(subtotal.max(BigDecimal.ZERO));

        PromoCodeSnapshot promo = (lockForUpdate
                ? promoCodePort.findByCodeIgnoreCaseForUpdate(code)
                : promoCodePort.findByCodeIgnoreCase(code))
                .orElseThrow(() -> new DomainException(
                        "PROMO_INVALID",
                        msg(locale,
                                "Promo code '" + code + "' is invalid or does not exist.",
                                "رمز الخصم '" + code + "' غير صالح أو غير موجود.")));

        if (!promo.isActive()) {
            throw new DomainException(
                    "PROMO_INACTIVE",
                    msg(locale,
                            "Promo code '" + promo.code() + "' is no longer active.",
                            "رمز الخصم '" + promo.code() + "' غير نشط حالياً."));
        }

        Instant now = Instant.now();
        if (promo.startsAt() != null && now.isBefore(promo.startsAt())) {
            throw new DomainException(
                    "PROMO_NOT_STARTED",
                    msg(locale,
                            "Promo code '" + promo.code() + "' is not yet active.",
                            "رمز الخصم '" + promo.code() + "' لم يبدأ بعد."));
        }
        if (promo.expiresAt() != null && now.isAfter(promo.expiresAt())) {
            throw new DomainException(
                    "PROMO_EXPIRED",
                    msg(locale,
                            "Promo code '" + promo.code() + "' has expired.",
                            "انتهت صلاحية رمز الخصم '" + promo.code() + "'."));
        }

        if (promo.minOrderJod() != null && safeSubtotal.compareTo(promo.minOrderJod()) < 0) {
            BigDecimal minFormatted = OrderEntity.roundMoney(promo.minOrderJod());
            throw new DomainException(
                    "PROMO_MIN_ORDER_NOT_MET",
                    msg(locale,
                            "Minimum order amount of " + minFormatted + " JOD is required for promo code '" + promo.code() + "'.",
                            "الحد الأدنى للطلب هو " + minFormatted + " دينار لاستخدام رمز الخصم '" + promo.code() + "'."));
        }

        if (promo.maxUses() != null && promo.usedCount() >= promo.maxUses()) {
            throw new DomainException(
                    "PROMO_EXHAUSTED",
                    msg(locale,
                            "Promo code '" + promo.code() + "' has reached its maximum usage limit.",
                            "تم استنفاد الحد الأقصى لاستخدام رمز الخصم '" + promo.code() + "'."));
        }

        String effectiveUserId = (userId == null || userId.isBlank() || userId.startsWith(DefaultSubmitOrderCommand.GUEST_PREFIX))
                ? null
                : userId.trim();
        String effectiveEmail = (email == null || email.isBlank())
                ? null
                : email.trim().toLowerCase(Locale.ROOT);

        if (promo.perUserLimit() != null && (effectiveUserId != null || effectiveEmail != null)) {
            long priorUses = promoCodePort.countRedemptionsForUserOrEmail(promo.id(), effectiveUserId, effectiveEmail);
            if (priorUses >= promo.perUserLimit()) {
                throw new DomainException(
                        "PROMO_USER_LIMIT_REACHED",
                        msg(locale,
                                "You have already used promo code '" + promo.code() + "' the maximum number of times.",
                                "لقد استخدمت رمز الخصم '" + promo.code() + "' بالحد الأقصى المسموح به."));
            }
        }

        BigDecimal rawDiscount = calculateDiscount(promo.discountType(), promo.value(), safeSubtotal);
        BigDecimal clampedDiscount = OrderEntity.roundMoney(rawDiscount.min(safeSubtotal).max(BigDecimal.ZERO));
        BigDecimal discountedSubtotal = OrderEntity.roundMoney(safeSubtotal.subtract(clampedDiscount).max(BigDecimal.ZERO));

        return new PromoCalculation(
                promo.id(),
                promo.code(),
                promo.discountType(),
                promo.value(),
                clampedDiscount,
                discountedSubtotal,
                promo.stackable());
    }

    public void recordRedemptionAtomically(
            String promoId,
            String orderId,
            String userId,
            String email,
            BigDecimal discountAmount) {
        if (promoId == null || promoId.isBlank()) {
            return;
        }
        Locale locale = currentLocale();
        Instant now = Instant.now();
        boolean incremented = promoCodePort.incrementUsedCountAtomically(promoId, now);
        if (!incremented) {
            throw new DomainException(
                    "PROMO_EXHAUSTED",
                    msg(locale,
                            "Promo code has reached its maximum usage limit.",
                            "تم استنفاد الحد الأقصى لاستخدام رمز الخصم."));
        }
        String effectiveUserId = (userId == null || userId.isBlank() || userId.startsWith(DefaultSubmitOrderCommand.GUEST_PREFIX))
                ? null
                : userId.trim();
        String effectiveEmail = (email == null || email.isBlank())
                ? null
                : email.trim().toLowerCase(Locale.ROOT);
        promoCodePort.recordRedemption(
                promoId,
                orderId,
                effectiveUserId,
                effectiveEmail,
                OrderEntity.roundMoney(discountAmount),
                now);
    }

    public static BigDecimal calculateDiscount(DiscountType type, BigDecimal value, BigDecimal subtotal) {
        if (type == null || value == null || subtotal == null
                || value.compareTo(BigDecimal.ZERO) <= 0
                || subtotal.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        BigDecimal raw = switch (type) {
            case PERCENTAGE -> subtotal.multiply(value)
                    .divide(BigDecimal.valueOf(100), 6, RoundingMode.HALF_UP);
            case FIXED -> value;
        };
        return OrderEntity.roundMoney(raw.min(subtotal).max(BigDecimal.ZERO));
    }

    public static String normalizeAndRejectStacking(String rawCode, Locale locale) {
        if (rawCode == null || rawCode.isBlank()) {
            throw new DomainException(
                    "PROMO_INVALID",
                    msg(locale, "Promo code must not be blank.", "يرجى إدخال رمز الخصم."));
        }
        String trimmed = rawCode.trim();
        if (trimmed.contains(",") || trimmed.contains(";") || trimmed.contains("+")
                || trimmed.split("\\s+").length > 1) {
            throw new DomainException(
                    "PROMO_STACKING_NOT_ALLOWED",
                    msg(locale,
                            "Only one promo code can be applied per order.",
                            "يمكن استخدام رمز خصم واحد فقط لكل طلب."));
        }
        return trimmed.toUpperCase(Locale.ROOT);
    }

    private static Locale currentLocale() {
        RequesterContext ctx = RequesterContextHolder.getContext();
        return (ctx != null && ctx.locale() != null) ? ctx.locale() : Locale.ENGLISH;
    }

    private static String msg(Locale locale, String en, String ar) {
        return (locale != null && "ar".equalsIgnoreCase(locale.getLanguage())) ? ar : en;
    }
}
