package com.ruml.ecommerce.core.order.usecase;

import com.ruml.ecommerce.core.inventory.usecase.InventoryService;
import com.ruml.ecommerce.core.inventory.usecase.InventoryService.ReservationItem;
import com.ruml.ecommerce.core.order.entity.OrderEntity;
import com.ruml.ecommerce.core.order.entity.OrderItem;
import com.ruml.ecommerce.core.order.entity.OrderItemCustomization;
import com.ruml.ecommerce.core.order.entity.readmodel.OrderReadModel;
import com.ruml.ecommerce.core.order.factory.request.SubmitOrderRequest;
import com.ruml.ecommerce.core.order.factory.request.SubmitOrderRequest.CartItemRequest;
import com.ruml.ecommerce.core.order.factory.request.SubmitOrderRequest.CustomizationRequest;
import com.ruml.ecommerce.core.order.factory.response.CheckoutQuoteResponse;
import com.ruml.ecommerce.core.order.factory.response.CheckoutQuoteResponse.QuotedLineItem;
import com.ruml.ecommerce.core.order.factory.response.OrderResponse;
import com.ruml.ecommerce.core.order.identity.OrderId;
import com.ruml.ecommerce.core.order.port.OrderCatalogPort;
import com.ruml.ecommerce.core.order.port.OrderCatalogPort.CarFreshenerSnapshot;
import com.ruml.ecommerce.core.order.port.OrderCatalogPort.OfferItemSnapshot;
import com.ruml.ecommerce.core.order.port.OrderCatalogPort.OfferSnapshot;
import com.ruml.ecommerce.core.order.port.OrderPort;
import com.ruml.ecommerce.core.order.usecase.PricingCalculationService.ItemKind;
import com.ruml.ecommerce.core.order.usecase.PricingCalculationService.ResolvedLine;
import com.ruml.ecommerce.core.perfume.entity.PerfumeEntity;
import com.ruml.ecommerce.core.perfume.entity.ProductVariantEntity;
import com.ruml.ecommerce.core.perfume.identity.PerfumeId;
import com.ruml.ecommerce.core.perfume.port.PerfumePort;
import com.ruml.ecommerce.core.perfume.port.ProductVariantPort;
import com.ruml.ecommerce.core.shared.event.OrderConfirmedEvent;
import com.ruml.ecommerce.core.shared.event.OrderConfirmedEvent.OrderLineSummary;
import com.ruml.ecommerce.core.shared.exception.DomainException;
import com.ruml.ecommerce.core.shared.port.EventPublisherPort;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContext;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContextHolder;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.transaction.annotation.Transactional;

public class DefaultSubmitOrderCommand implements SubmitOrderCommand {

    public static final String GUEST_PREFIX = "guest:";

    private final OrderPort orderPort;
    private final PerfumePort perfumePort;
    private final ProductVariantPort variantPort;
    private final OrderCatalogPort catalogPort;
    private final InventoryService inventoryService;
    private final PricingCalculationService pricingService;
    private final PromoService promoService;
    private final EventPublisherPort eventPublisher;

    public DefaultSubmitOrderCommand(
            OrderPort orderPort,
            PerfumePort perfumePort,
            ProductVariantPort variantPort,
            OrderCatalogPort catalogPort,
            InventoryService inventoryService) {
        this(orderPort, perfumePort, variantPort, catalogPort, inventoryService,
                new PricingCalculationService(perfumePort, variantPort, catalogPort), null, null);
    }

    public DefaultSubmitOrderCommand(
            OrderPort orderPort,
            PerfumePort perfumePort,
            ProductVariantPort variantPort,
            OrderCatalogPort catalogPort,
            InventoryService inventoryService,
            PricingCalculationService pricingService) {
        this(orderPort, perfumePort, variantPort, catalogPort, inventoryService, pricingService, null, null);
    }

    public DefaultSubmitOrderCommand(
            OrderPort orderPort,
            PerfumePort perfumePort,
            ProductVariantPort variantPort,
            OrderCatalogPort catalogPort,
            InventoryService inventoryService,
            PricingCalculationService pricingService,
            PromoService promoService) {
        this(orderPort, perfumePort, variantPort, catalogPort, inventoryService, pricingService, promoService, null);
    }

    public DefaultSubmitOrderCommand(
            OrderPort orderPort,
            PerfumePort perfumePort,
            ProductVariantPort variantPort,
            OrderCatalogPort catalogPort,
            InventoryService inventoryService,
            PricingCalculationService pricingService,
            EventPublisherPort eventPublisher) {
        this(orderPort, perfumePort, variantPort, catalogPort, inventoryService, pricingService, null, eventPublisher);
    }

    public DefaultSubmitOrderCommand(
            OrderPort orderPort,
            PerfumePort perfumePort,
            ProductVariantPort variantPort,
            OrderCatalogPort catalogPort,
            InventoryService inventoryService,
            PricingCalculationService pricingService,
            PromoService promoService,
            EventPublisherPort eventPublisher) {
        this.orderPort = orderPort;
        this.perfumePort = perfumePort;
        this.variantPort = variantPort;
        this.catalogPort = catalogPort;
        this.inventoryService = inventoryService;
        this.pricingService = pricingService;
        this.promoService = promoService;
        this.eventPublisher = eventPublisher;
    }

    @Override
    @Transactional
    public OrderResponse execute(SubmitOrderRequest input) {
        if (input == null || input.items() == null || input.items().isEmpty()) {
            throw new DomainException("EMPTY_ORDER_ITEMS", "Order must contain at least one item");
        }

        // Pre-resolve offers and collect all variant IDs in sorted ascending order BEFORE reading any
        // ProductVariantEntity, so PostgreSQL row locks are acquired on the very first SELECT.
        // This avoids stale Hibernate L1 cache versions and deadlocks across multi-SKU orders.
        Map<String, OfferSnapshot> offerCache = new HashMap<>();
        Map<Integer, String> matchedVariantIdByIndex = new HashMap<>();
        Set<String> variantIdsToLock = new TreeSet<>();

        for (int i = 0; i < input.items().size(); i++) {
            CartItemRequest req = input.items().get(i);
            if (req == null) {
                throw new DomainException("INVALID_ORDER_ITEM", "Order item must not be null");
            }
            if (hasText(req.variantId())) {
                variantIdsToLock.add(req.variantId().trim());
            } else if (!hasText(req.carFreshenerId()) && hasText(req.offerId())) {
                String offerId = req.offerId().trim();
                OfferSnapshot offer = catalogPort.findOfferById(offerId)
                        .filter(OfferSnapshot::isActive)
                        .orElseThrow(() -> new DomainException(
                                "OFFER_NOT_FOUND", "Offer not found: " + req.offerId()));
                offerCache.put(offerId, offer);
                if (offer.items() != null) {
                    for (OfferItemSnapshot offerItem : offer.items()) {
                        variantIdsToLock.add(offerItem.variantId());
                    }
                }
            } else if (!hasText(req.carFreshenerId()) && hasText(req.perfumeId())) {
                String bottleId = req.customization() != null ? req.customization().bottleId() : null;
                if (hasText(bottleId)) {
                    Optional<String> matchedId = variantPort.findActiveIdByPerfumeIdAndBottleId(
                            req.perfumeId().trim(), bottleId.trim());
                    if (matchedId.isPresent()) {
                        matchedVariantIdByIndex.put(i, matchedId.get());
                        variantIdsToLock.add(matchedId.get());
                    }
                }
            }
        }

        Map<String, ProductVariantEntity> lockedVariants = variantIdsToLock.isEmpty()
                ? Map.of()
                : variantPort.findAllByIdInForUpdate(new ArrayList<>(variantIdsToLock)).stream()
                        .collect(Collectors.toMap(ProductVariantEntity::getId, Function.identity()));

        List<ResolvedLine> resolvedLines = new ArrayList<>();
        List<OrderItemCustomization> customizations = new ArrayList<>();
        List<ReservationItem> reservations = new ArrayList<>();
        for (int i = 0; i < input.items().size(); i++) {
            ResolvedOrderLine resolved = resolveOrderItem(
                    input.items().get(i),
                    lockedVariants,
                    offerCache,
                    matchedVariantIdByIndex.get(i),
                    reservations);
            resolvedLines.add(resolved.line());
            customizations.add(resolved.customization());
        }

        String customerId = resolveCustomerId();

        // Single authoritative pricing path shared with POST /api/checkout/quote.
        PricingCalculationService.QuoteWithPromo quoteWithPromo =
                pricingService.calculateFromResolvedLinesWithPromo(
                        resolvedLines,
                        input.country(),
                        input.governorate(),
                        input.promoCode(),
                        input.displayCurrency(),
                        customerId,
                        input.customerEmail(),
                        true);
        CheckoutQuoteResponse quote = quoteWithPromo.quote();
        PromoService.PromoCalculation appliedPromo = quoteWithPromo.promo();

        List<OrderItem> items = new ArrayList<>(resolvedLines.size());
        for (int i = 0; i < resolvedLines.size(); i++) {
            ResolvedLine line = resolvedLines.get(i);
            QuotedLineItem quoted = quote.items().get(i);
            items.add(new OrderItem(
                    line.perfumeId(),
                    line.variantId(),
                    line.carFreshenerId(),
                    line.offerId(),
                    line.sku(),
                    line.quantity(),
                    quoted.unitPrice(),
                    customizations.get(i)));
        }

        OrderEntity order = new OrderEntity(
                new OrderId(UUID.randomUUID().toString()),
                customerId,
                items,
                quote.currency(),
                quote.discountAmount(),
                quote.shippingFee(),
                quote.taxRate(),
                quote.taxInclusive(),
                input.country(),
                input.governorate(),
                input.city(),
                input.streetAddress(),
                input.customerName(),
                input.customerEmail(),
                input.customerPhone()
        );

        // Flush order row first inside the same transaction so inventory_movements and promo_redemptions FKs reference it.
        // Any DomainException from reserveForOrder or recordRedemptionAtomically rolls back the entire transaction atomically.
        orderPort.saveAndFlush(order);

        if (appliedPromo != null && promoService != null) {
            promoService.recordRedemptionAtomically(
                    appliedPromo.promoId(),
                    order.getId().value(),
                    customerId,
                    input.customerEmail(),
                    quote.discountAmount());
        }

        if (!reservations.isEmpty()) {
            List<ReservationItem> sortedItems = reservations.stream()
                    .sorted(Comparator.comparing(ReservationItem::variantId))
                    .toList();
            inventoryService.reserveForOrder(order.getId().value(), sortedItems, customerId);
        }

        if (eventPublisher != null && hasText(order.getCustomerEmail())) {
            List<OrderLineSummary> lines = order.getItems().stream()
                    .map(item -> new OrderLineSummary(
                            resolveLineLabel(item),
                            item.getQuantity(),
                            item.getUnitPrice(),
                            item.getTotalPrice()))
                    .toList();
            eventPublisher.publish(new OrderConfirmedEvent(
                    order.getId().value(),
                    order.getCustomerEmail(),
                    order.getCustomerName(),
                    order.getCurrency(),
                    order.getSubtotal(),
                    order.getDiscountAmount(),
                    order.getShippingFee(),
                    order.getTax(),
                    order.getTotal(),
                    order.getPaymentMethod(),
                    null,
                    order.getCliqSenderRef(),
                    null,
                    lines,
                    null));
        }

        OrderReadModel readModel = new OrderReadModel(
                order.getId().value(),
                order.getCustomerId(),
                order.getStatus(),
                order.getItems(),
                order.getSubtotal(),
                order.getTax(),
                order.getTotal(),
                order.getCurrency(),
                order.getDiscountAmount(),
                order.getShippingFee(),
                order.getCountry(),
                order.getGovernorate(),
                order.getCity(),
                order.getStreetAddress(),
                order.getCustomerName(),
                order.getCustomerEmail(),
                order.getCustomerPhone(),
                order.getCarrier(),
                order.getTrackingNumber()
        );
        return new OrderResponse(readModel);
    }

    private record ResolvedOrderLine(ResolvedLine line, OrderItemCustomization customization) {}

    private ResolvedOrderLine resolveOrderItem(
            CartItemRequest req,
            Map<String, ProductVariantEntity> lockedVariants,
            Map<String, OfferSnapshot> offerCache,
            String matchedVariantId,
            List<ReservationItem> reservations) {
        OrderItemCustomization customization = buildCustomization(req.customization());

        if (hasText(req.variantId())) {
            String variantId = req.variantId().trim();
            ProductVariantEntity variant = Optional.ofNullable(lockedVariants.get(variantId))
                    .filter(ProductVariantEntity::isActive)
                    .orElseThrow(() -> new DomainException(
                            "VARIANT_NOT_FOUND", "Variant not found: " + req.variantId()));
            if (customization == null) {
                customization = new OrderItemCustomization(null, null, null, null, null, variant.getBottleId());
            }
            reservations.add(new ReservationItem(variant.getId(), req.quantity(), 1));
            return new ResolvedOrderLine(
                    new ResolvedLine(
                            variant.getPerfumeId(),
                            variant.getId(),
                            null,
                            null,
                            variant.getSku(),
                            req.quantity(),
                            variant.getPriceJod(),
                            ItemKind.VARIANT),
                    customization);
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
            assertAvailableStock(cf.stockQuantity(), req.quantity(), cf.id());
            return new ResolvedOrderLine(
                    new ResolvedLine(
                            null,
                            null,
                            cf.id(),
                            null,
                            "CF-" + cf.id(),
                            req.quantity(),
                            cf.price(),
                            ItemKind.CAR_FRESHENER),
                    customization);
        }

        if (hasText(req.offerId())) {
            String offerId = req.offerId().trim();
            OfferSnapshot offer = offerCache.get(offerId);
            if (offer == null) {
                offer = catalogPort.findOfferById(offerId)
                        .filter(OfferSnapshot::isActive)
                        .orElseThrow(() -> new DomainException(
                                "OFFER_NOT_FOUND", "Offer not found: " + req.offerId()));
            }
            if (offer.items() != null) {
                for (OfferItemSnapshot offerItem : offer.items()) {
                    ProductVariantEntity variant = Optional.ofNullable(lockedVariants.get(offerItem.variantId()))
                            .filter(ProductVariantEntity::isActive)
                            .orElseThrow(() -> new DomainException(
                                    "VARIANT_NOT_FOUND", "Bundle variant not found: " + offerItem.variantId()));
                    int required = Math.multiplyExact(offerItem.quantity(), req.quantity());
                    reservations.add(new ReservationItem(variant.getId(), required, 1));
                }
            }
            return new ResolvedOrderLine(
                    new ResolvedLine(
                            null,
                            null,
                            null,
                            offer.id(),
                            "OFFER-" + offer.id(),
                            req.quantity(),
                            offer.price(),
                            ItemKind.OFFER),
                    customization);
        }

        if (hasText(req.perfumeId())) {
            String perfumeIdStr = req.perfumeId().trim();
            if (hasText(matchedVariantId)) {
                ProductVariantEntity variant = Optional.ofNullable(lockedVariants.get(matchedVariantId))
                        .filter(ProductVariantEntity::isActive)
                        .orElseThrow(() -> new DomainException(
                                "VARIANT_NOT_FOUND", "Variant not found: " + matchedVariantId));
                reservations.add(new ReservationItem(variant.getId(), req.quantity(), 1));
                return new ResolvedOrderLine(
                        new ResolvedLine(
                                variant.getPerfumeId(),
                                variant.getId(),
                                null,
                                null,
                                variant.getSku(),
                                req.quantity(),
                                variant.getPriceJod(),
                                ItemKind.VARIANT),
                        customization);
            }

            PerfumeEntity perfume = perfumePort.findById(new PerfumeId(perfumeIdStr))
                    .orElseThrow(() -> new DomainException(
                            "PERFUME_NOT_FOUND", "Perfume not found: " + perfumeIdStr));
            assertAvailableStock(perfume.getStockQuantity(), req.quantity(), perfume.getId().value());
            return new ResolvedOrderLine(
                    new ResolvedLine(
                            perfume.getId().value(),
                            null,
                            null,
                            null,
                            null,
                            req.quantity(),
                            perfume.getPrice(),
                            ItemKind.PERFUME),
                    customization);
        }

        throw new DomainException(
                "INVALID_PERFUME_ID",
                "Order item must specify variantId, carFreshenerId, offerId, or perfumeId");
    }

    private OrderItemCustomization buildCustomization(CustomizationRequest req) {
        if (req == null) {
            return null;
        }
        OrderItemCustomization customization = new OrderItemCustomization(
                req.decorationType(),
                req.engravingText(),
                req.frontImageUrl(),
                req.backImageUrl(),
                req.holePosition(),
                req.bottleId());
        if (customization.getBottleId() != null && !catalogPort.bottleExists(customization.getBottleId())) {
            throw new DomainException("BOTTLE_NOT_FOUND", "Bottle not found: " + customization.getBottleId());
        }
        return customization.isEmpty() ? null : customization;
    }

    private static void assertAvailableStock(int availableStock, int requestedQty, String label) {
        if (requestedQty > 0 && availableStock < requestedQty) {
            throw new DomainException(
                    "OUT_OF_STOCK",
                    "Insufficient stock for " + label + " (available: " + availableStock + ", requested: " + requestedQty + ")");
        }
    }

    private static boolean hasText(String s) {
        return s != null && !s.isBlank();
    }

    private static String resolveLineLabel(OrderItem item) {
        if (hasText(item.getSku())) {
            return item.getSku();
        }
        if (hasText(item.getPerfumeId())) {
            return item.getPerfumeId();
        }
        if (hasText(item.getVariantId())) {
            return item.getVariantId();
        }
        if (hasText(item.getCarFreshenerId())) {
            return item.getCarFreshenerId();
        }
        return hasText(item.getOfferId()) ? item.getOfferId() : "Item";
    }

    private String resolveCustomerId() {
        RequesterContext requester = RequesterContextHolder.getContext();
        if (requester != null && requester.userId() != null && !requester.userId().isBlank()) {
            return requester.userId();
        }
        return GUEST_PREFIX + UUID.randomUUID();
    }
}
