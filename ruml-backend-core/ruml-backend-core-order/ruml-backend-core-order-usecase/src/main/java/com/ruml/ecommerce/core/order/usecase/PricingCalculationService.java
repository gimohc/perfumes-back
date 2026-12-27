package com.ruml.ecommerce.core.order.usecase;

import com.ruml.ecommerce.core.order.entity.OrderEntity;
import com.ruml.ecommerce.core.order.factory.request.SubmitOrderRequest.CartItemRequest;
import com.ruml.ecommerce.core.order.factory.response.CheckoutQuoteResponse;
import com.ruml.ecommerce.core.order.factory.response.CheckoutQuoteResponse.QuotedLineItem;
import com.ruml.ecommerce.core.order.port.OrderCatalogPort;
import com.ruml.ecommerce.core.order.port.OrderCatalogPort.CarFreshenerSnapshot;
import com.ruml.ecommerce.core.order.port.OrderCatalogPort.OfferSnapshot;
import com.ruml.ecommerce.core.order.port.OrderCatalogPort.StorePricingSnapshot;
import com.ruml.ecommerce.core.perfume.entity.PerfumeEntity;
import com.ruml.ecommerce.core.perfume.entity.ProductVariantEntity;
import com.ruml.ecommerce.core.perfume.identity.PerfumeId;
import com.ruml.ecommerce.core.perfume.port.PerfumePort;
import com.ruml.ecommerce.core.perfume.port.ProductVariantPort;
import com.ruml.ecommerce.core.shared.exception.DomainException;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContext;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContextHolder;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

public class PricingCalculationService {

    public static final String DEFAULT_CURRENCY = "JOD";
    public static final BigDecimal DEFAULT_TAX_RATE = new BigDecimal("0.1600");
    public static final BigDecimal DEFAULT_USD_RATE = new BigDecimal("1.4100");
    public static final BigDecimal DEFAULT_FREE_SHIPPING_THRESHOLD = new BigDecimal("150.00");

    public static final String REGION_JORDAN = "JO";
    public static final String REGION_SA = "SA";
    public static final String REGION_AE = "AE";
    public static final String REGION_QA = "QA";
    public static final String REGION_US = "US";
    public static final String REGION_OTHER = "OTHER";

    private final PerfumePort perfumePort;
    private final ProductVariantPort variantPort;
    private final OrderCatalogPort catalogPort;
    private final PromoService promoService;

    public PricingCalculationService(
            PerfumePort perfumePort,
            ProductVariantPort variantPort,
            OrderCatalogPort catalogPort) {
        this(perfumePort, variantPort, catalogPort, null);
    }

    public PricingCalculationService(
            PerfumePort perfumePort,
            ProductVariantPort variantPort,
            OrderCatalogPort catalogPort,
            PromoService promoService) {
        this.perfumePort = perfumePort;
        this.variantPort = variantPort;
        this.catalogPort = catalogPort;
        this.promoService = promoService;
    }

    public enum ItemKind {
        PERFUME,
        VARIANT,
        CAR_FRESHENER,
        OFFER
    }

    public record ResolvedLine(
            String perfumeId,
            String variantId,
            String carFreshenerId,
            String offerId,
            String sku,
            int quantity,
            BigDecimal baseUnitPrice,
            ItemKind kind
    ) {}

    public record ShippingRule(
            String region,
            BigDecimal fee,
            BigDecimal freeThreshold
    ) {}

    /**
     * Authoritative quote calculation used by {@code POST /api/checkout/quote}.
     * Resolves prices from the catalog DB, applies volume pricing tiers, calculates
     * region-specific shipping and free-shipping progress, and applies store VAT
     * rounded {@link RoundingMode#HALF_UP} to 2 decimals.
     */
    public CheckoutQuoteResponse calculateQuote(
            List<CartItemRequest> items,
            String country,
            String governorate,
            String promoCode,
            String displayCurrency) {
        if (items == null || items.isEmpty()) {
            throw new DomainException("EMPTY_ORDER_ITEMS", "Quote must contain at least one item");
        }

        List<ResolvedLine> resolvedLines = new ArrayList<>(items.size());
        for (CartItemRequest req : items) {
            if (req == null) {
                throw new DomainException("INVALID_ORDER_ITEM", "Quote item must not be null");
            }
            resolvedLines.add(resolveLineReadOnly(req));
        }
        RequesterContext requester = RequesterContextHolder.getContext();
        String userId = (requester != null && requester.userId() != null && !requester.userId().isBlank())
                ? requester.userId()
                : null;
        return calculateFromResolvedLines(resolvedLines, country, governorate, promoCode, displayCurrency, userId, null, false);
    }

    /**
     * Calculates pricing using already-resolved (and optionally row-locked) catalog lines.
     * Shared identically by both {@code POST /api/checkout/quote} and {@code POST /api/orders}.
     */
    public CheckoutQuoteResponse calculateFromResolvedLines(
            List<ResolvedLine> resolvedLines,
            String country,
            String governorate,
            String promoCode,
            String displayCurrency) {
        return calculateFromResolvedLines(resolvedLines, country, governorate, promoCode, displayCurrency, null, null, false);
    }

    public CheckoutQuoteResponse calculateFromResolvedLines(
            List<ResolvedLine> resolvedLines,
            String country,
            String governorate,
            String promoCode,
            String displayCurrency,
            String userId,
            String customerEmail,
            boolean lockPromoForUpdate) {
        return calculateFromResolvedLinesWithPromo(
                resolvedLines, country, governorate, promoCode, displayCurrency, userId, customerEmail, lockPromoForUpdate)
                .quote();
    }

    public record QuoteWithPromo(CheckoutQuoteResponse quote, PromoService.PromoCalculation promo) {}

    public QuoteWithPromo calculateFromResolvedLinesWithPromo(
            List<ResolvedLine> resolvedLines,
            String country,
            String governorate,
            String promoCode,
            String displayCurrency,
            String userId,
            String customerEmail,
            boolean lockPromoForUpdate) {
        if (resolvedLines == null || resolvedLines.isEmpty()) {
            throw new DomainException("EMPTY_ORDER_ITEMS", "Order must contain at least one item");
        }

        StorePricingSnapshot storePricing = catalogPort.findDefaultStorePricing()
                .orElseGet(PricingCalculationService::defaultStorePricing);

        String baseCurrency = hasText(storePricing.currency())
                ? storePricing.currency().trim().toUpperCase(Locale.ROOT)
                : DEFAULT_CURRENCY;
        BigDecimal taxRate = storePricing.taxRate() != null ? storePricing.taxRate() : DEFAULT_TAX_RATE;
        boolean taxInclusive = storePricing.taxInclusive();
        BigDecimal usdRate = (storePricing.usdExchangeRate() != null
                && storePricing.usdExchangeRate().compareTo(BigDecimal.ZERO) > 0)
                ? storePricing.usdExchangeRate()
                : DEFAULT_USD_RATE;

        String normalizedDisplayCurrency = resolveDisplayCurrency(displayCurrency, baseCurrency);
        BigDecimal exchangeRate = "USD".equals(normalizedDisplayCurrency) && !"USD".equals(baseCurrency)
                ? usdRate
                : BigDecimal.ONE;

        List<QuotedLineItem> quotedItems = new ArrayList<>(resolvedLines.size());
        BigDecimal subtotal = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        for (ResolvedLine line : resolvedLines) {
            if (line.quantity() <= 0) {
                throw new IllegalArgumentException("Quantity must be greater than zero");
            }
            BigDecimal baseUnitPrice = OrderEntity.roundMoney(line.baseUnitPrice());
            int discountPercent = resolveVolumeDiscountPercent(line.kind(), line.quantity());
            BigDecimal unitPrice = applyVolumeDiscount(baseUnitPrice, discountPercent);
            BigDecimal lineTotal = OrderEntity.roundMoney(unitPrice.multiply(BigDecimal.valueOf(line.quantity())));
            subtotal = OrderEntity.roundMoney(subtotal.add(lineTotal));

            quotedItems.add(new QuotedLineItem(
                    line.perfumeId(),
                    line.variantId(),
                    line.carFreshenerId(),
                    line.offerId(),
                    line.sku(),
                    line.quantity(),
                    baseUnitPrice,
                    unitPrice,
                    lineTotal,
                    discountPercent,
                    convert(unitPrice, exchangeRate),
                    convert(lineTotal, exchangeRate)));
        }

        String normalizedPromo = hasText(promoCode) ? promoCode.trim().toUpperCase(Locale.ROOT) : null;
        BigDecimal discountAmount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        PromoService.PromoCalculation appliedPromo = null;
        if (hasText(promoCode) && promoService != null) {
            appliedPromo = lockPromoForUpdate
                    ? promoService.validateAndCalculateForUpdate(promoCode, subtotal, userId, customerEmail)
                    : promoService.validateAndCalculate(promoCode, subtotal, userId, customerEmail);
            normalizedPromo = appliedPromo.code();
            discountAmount = appliedPromo.discountAmount();
        }

        BigDecimal discountedSubtotal = OrderEntity.roundMoney(subtotal.subtract(discountAmount).max(BigDecimal.ZERO));

        ShippingRule rule = resolveShippingRule(storePricing, country, governorate);
        BigDecimal freeThreshold = rule.freeThreshold() != null
                ? OrderEntity.roundMoney(rule.freeThreshold())
                : null;

        BigDecimal shippingFee;
        BigDecimal amountRemainingForFreeShipping;
        if (freeThreshold != null && freeThreshold.compareTo(BigDecimal.ZERO) > 0) {
            if (discountedSubtotal.compareTo(freeThreshold) >= 0) {
                shippingFee = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
                amountRemainingForFreeShipping = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            } else {
                shippingFee = OrderEntity.roundMoney(rule.fee());
                amountRemainingForFreeShipping = OrderEntity.roundMoney(freeThreshold.subtract(discountedSubtotal));
            }
        } else {
            shippingFee = OrderEntity.roundMoney(rule.fee());
            amountRemainingForFreeShipping = null;
        }

        BigDecimal tax = OrderEntity.calculateTax(discountedSubtotal, taxRate, taxInclusive);
        BigDecimal total = taxInclusive
                ? OrderEntity.roundMoney(discountedSubtotal.add(shippingFee))
                : OrderEntity.roundMoney(discountedSubtotal.add(tax).add(shippingFee));

        CheckoutQuoteResponse quote = new CheckoutQuoteResponse(
                quotedItems,
                subtotal,
                discountAmount,
                shippingFee,
                freeThreshold,
                amountRemainingForFreeShipping,
                taxRate,
                taxInclusive,
                tax,
                total,
                baseCurrency,
                normalizedDisplayCurrency,
                exchangeRate,
                rule.region(),
                convert(subtotal, exchangeRate),
                convert(discountAmount, exchangeRate),
                convert(shippingFee, exchangeRate),
                freeThreshold != null ? convert(freeThreshold, exchangeRate) : null,
                amountRemainingForFreeShipping != null ? convert(amountRemainingForFreeShipping, exchangeRate) : null,
                convert(tax, exchangeRate),
                convert(total, exchangeRate),
                normalizedPromo
        );
        return new QuoteWithPromo(quote, appliedPromo);
    }

    /**
     * Authoritative server-side volume pricing tiers:
     * - Car fresheners (bulk/custom): 10+ -> 10%, 50+ -> 15%, 100+ -> 20%
     * - Perfumes / Variants (corporate/B2B): 10+ -> 5%, 50+ -> 10%, 100+ -> 15%
     * - Offers / Bundles: 0% (already bundled price)
     */
    public static int resolveVolumeDiscountPercent(ItemKind kind, int quantity) {
        if (kind == ItemKind.CAR_FRESHENER) {
            if (quantity >= 100) return 20;
            if (quantity >= 50) return 15;
            if (quantity >= 10) return 10;
            return 0;
        }
        if (kind == ItemKind.PERFUME || kind == ItemKind.VARIANT) {
            if (quantity >= 100) return 15;
            if (quantity >= 50) return 10;
            if (quantity >= 10) return 5;
            return 0;
        }
        return 0;
    }

    public static BigDecimal applyVolumeDiscount(BigDecimal baseUnitPrice, int discountPercent) {
        if (discountPercent <= 0) {
            return OrderEntity.roundMoney(baseUnitPrice);
        }
        BigDecimal multiplier = BigDecimal.valueOf(100 - discountPercent)
                .divide(BigDecimal.valueOf(100), 6, RoundingMode.HALF_UP);
        return OrderEntity.roundMoney(baseUnitPrice.multiply(multiplier));
    }

    public static String normalizeRegion(String country) {
        if (!hasText(country)) {
            return REGION_JORDAN;
        }
        String cleaned = country.trim().toLowerCase(Locale.ROOT);
        return switch (cleaned) {
            case "jordan", "jo", "jor" -> REGION_JORDAN;
            case "sa", "sau", "saudi arabia", "ksa" -> REGION_SA;
            case "ae", "are", "uae", "united arab emirates" -> REGION_AE;
            case "qa", "qat", "qatar" -> REGION_QA;
            case "us", "usa", "united states", "united states of america" -> REGION_US;
            default -> REGION_OTHER;
        };
    }

    @SuppressWarnings("unchecked")
    public static ShippingRule resolveShippingRule(
            StorePricingSnapshot storePricing,
            String country,
            String governorate) {
        String region = normalizeRegion(country);
        Map<String, Object> deliveryFees = storePricing != null ? storePricing.deliveryFees() : null;
        BigDecimal globalThreshold = (storePricing != null && storePricing.freeShippingThreshold() != null)
                ? storePricing.freeShippingThreshold()
                : DEFAULT_FREE_SHIPPING_THRESHOLD;

        if (REGION_JORDAN.equals(region)) {
            Map<String, Object> jordanFees = getMapIgnoreCase(deliveryFees, "jordan");
            Map<String, Object> entry = null;
            if (jordanFees != null && hasText(governorate)) {
                entry = getMapIgnoreCase(jordanFees, governorate.trim());
            }
            if (entry == null && jordanFees != null) {
                entry = getMapIgnoreCase(jordanFees, "default");
            }
            if (entry != null) {
                BigDecimal fee = readDecimal(entry, "fee", defaultJordanFee(governorate));
                BigDecimal threshold = entry.containsKey("freeThreshold")
                        ? readNullableDecimal(entry, "freeThreshold")
                        : globalThreshold;
                return new ShippingRule(REGION_JORDAN, fee, threshold);
            }
            return new ShippingRule(REGION_JORDAN, defaultJordanFee(governorate), globalThreshold);
        }

        // Non-Jordan regions: check explicit region key, then "international", then "OTHER".
        // Never fall back to Amman/Jordan domestic shipping!
        Map<String, Object> entry = getMapIgnoreCase(deliveryFees, region);
        if (entry == null) {
            entry = getMapIgnoreCase(deliveryFees, "international");
        }
        if (entry == null) {
            entry = getMapIgnoreCase(deliveryFees, REGION_OTHER);
        }
        if (entry != null) {
            BigDecimal fee = readDecimal(entry, "fee", defaultInternationalFee(region));
            BigDecimal threshold = entry.containsKey("freeThreshold")
                    ? readNullableDecimal(entry, "freeThreshold")
                    : defaultInternationalThreshold(region);
            return new ShippingRule(region, fee, threshold);
        }
        return new ShippingRule(region, defaultInternationalFee(region), defaultInternationalThreshold(region));
    }

    private ResolvedLine resolveLineReadOnly(CartItemRequest req) {
        if (hasText(req.variantId())) {
            String variantId = req.variantId().trim();
            ProductVariantEntity variant = variantPort.findById(variantId)
                    .filter(ProductVariantEntity::isActive)
                    .orElseThrow(() -> new DomainException(
                            "VARIANT_NOT_FOUND", "Variant not found: " + req.variantId()));
            return new ResolvedLine(
                    variant.getPerfumeId(),
                    variant.getId(),
                    null,
                    null,
                    variant.getSku(),
                    req.quantity(),
                    variant.getPriceJod(),
                    ItemKind.VARIANT);
        }

        if (hasText(req.carFreshenerId())) {
            CarFreshenerSnapshot cf = catalogPort.findCarFreshenerById(req.carFreshenerId().trim())
                    .filter(CarFreshenerSnapshot::isActive)
                    .orElseThrow(() -> new DomainException(
                            "CAR_FRESHENER_NOT_FOUND", "Car freshener not found: " + req.carFreshenerId()));
            if (req.quantity() < cf.moq()) {
                throw new DomainException(
                        "MOQ_NOT_MET",
                        "Minimum order quantity for car freshener " + cf.id() + " is " + cf.moq());
            }
            return new ResolvedLine(
                    null,
                    null,
                    cf.id(),
                    null,
                    "CF-" + cf.id(),
                    req.quantity(),
                    cf.price(),
                    ItemKind.CAR_FRESHENER);
        }

        if (hasText(req.offerId())) {
            String offerId = req.offerId().trim();
            OfferSnapshot offer = catalogPort.findOfferById(offerId)
                    .filter(OfferSnapshot::isActive)
                    .orElseThrow(() -> new DomainException(
                            "OFFER_NOT_FOUND", "Offer not found: " + req.offerId()));
            return new ResolvedLine(
                    null,
                    null,
                    null,
                    offer.id(),
                    "OFFER-" + offer.id(),
                    req.quantity(),
                    offer.price(),
                    ItemKind.OFFER);
        }

        if (hasText(req.perfumeId())) {
            String perfumeIdStr = req.perfumeId().trim();
            String bottleId = req.customization() != null ? req.customization().bottleId() : null;
            if (hasText(bottleId)) {
                Optional<String> matchedId = variantPort.findActiveIdByPerfumeIdAndBottleId(
                        perfumeIdStr, bottleId.trim());
                if (matchedId.isPresent()) {
                    ProductVariantEntity variant = variantPort.findById(matchedId.get())
                            .filter(ProductVariantEntity::isActive)
                            .orElseThrow(() -> new DomainException(
                                    "VARIANT_NOT_FOUND", "Variant not found: " + matchedId.get()));
                    return new ResolvedLine(
                            variant.getPerfumeId(),
                            variant.getId(),
                            null,
                            null,
                            variant.getSku(),
                            req.quantity(),
                            variant.getPriceJod(),
                            ItemKind.VARIANT);
                }
            }

            PerfumeEntity perfume = perfumePort.findById(new PerfumeId(perfumeIdStr))
                    .orElseThrow(() -> new DomainException(
                            "PERFUME_NOT_FOUND", "Perfume not found: " + perfumeIdStr));
            return new ResolvedLine(
                    perfume.getId().value(),
                    null,
                    null,
                    null,
                    null,
                    req.quantity(),
                    perfume.getPrice(),
                    ItemKind.PERFUME);
        }

        throw new DomainException(
                "INVALID_PERFUME_ID",
                "Order item must specify variantId, carFreshenerId, offerId, or perfumeId");
    }

    private static StorePricingSnapshot defaultStorePricing() {
        return new StorePricingSnapshot(
                DEFAULT_CURRENCY,
                DEFAULT_FREE_SHIPPING_THRESHOLD,
                Map.of(),
                DEFAULT_TAX_RATE,
                false,
                DEFAULT_USD_RATE);
    }

    private static String resolveDisplayCurrency(String requested, String fallback) {
        if (!hasText(requested)) {
            return fallback;
        }
        String upper = requested.trim().toUpperCase(Locale.ROOT);
        if ("USD".equals(upper) || "JOD".equals(upper)) {
            return upper;
        }
        return fallback;
    }

    private static BigDecimal convert(BigDecimal amountJod, BigDecimal rate) {
        if (rate.compareTo(BigDecimal.ONE) == 0) {
            return OrderEntity.roundMoney(amountJod);
        }
        return OrderEntity.roundMoney(amountJod.multiply(rate));
    }

    private static BigDecimal defaultJordanFee(String governorate) {
        if (hasText(governorate) && governorate.trim().equalsIgnoreCase("Amman")) {
            return new BigDecimal("3.00");
        }
        if (hasText(governorate) && governorate.trim().equalsIgnoreCase("Zarqa")) {
            return new BigDecimal("3.50");
        }
        if (hasText(governorate) && governorate.trim().equalsIgnoreCase("Aqaba")) {
            return new BigDecimal("5.00");
        }
        return new BigDecimal("4.00");
    }

    private static BigDecimal defaultInternationalFee(String region) {
        return switch (region) {
            case REGION_SA, REGION_AE, REGION_QA -> new BigDecimal("12.00");
            case REGION_US -> new BigDecimal("25.00");
            default -> new BigDecimal("20.00");
        };
    }

    private static BigDecimal defaultInternationalThreshold(String region) {
        return switch (region) {
            case REGION_SA, REGION_AE, REGION_QA -> new BigDecimal("200.00");
            case REGION_US -> new BigDecimal("300.00");
            default -> new BigDecimal("250.00");
        };
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> getMapIgnoreCase(Map<String, Object> map, String key) {
        if (map == null || key == null) {
            return null;
        }
        Object direct = map.get(key);
        if (direct instanceof Map<?, ?> directMap) {
            return (Map<String, Object>) directMap;
        }
        for (Map.Entry<String, Object> entry : map.entrySet()) {
            if (entry.getKey() != null && entry.getKey().equalsIgnoreCase(key)
                    && entry.getValue() instanceof Map<?, ?> matched) {
                return (Map<String, Object>) matched;
            }
        }
        return null;
    }

    private static BigDecimal readDecimal(Map<String, Object> map, String key, BigDecimal fallback) {
        BigDecimal parsed = readNullableDecimal(map, key);
        return parsed != null ? parsed : fallback;
    }

    private static BigDecimal readNullableDecimal(Map<String, Object> map, String key) {
        if (map == null || !map.containsKey(key)) {
            return null;
        }
        Object value = map.get(key);
        if (value == null) {
            return null;
        }
        if (value instanceof BigDecimal bd) {
            return OrderEntity.roundMoney(bd);
        }
        if (value instanceof Number num) {
            return OrderEntity.roundMoney(new BigDecimal(num.toString()));
        }
        if (value instanceof String s && !s.isBlank()) {
            try {
                return OrderEntity.roundMoney(new BigDecimal(s.trim()));
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    private static boolean hasText(String s) {
        return s != null && !s.isBlank();
    }
}
