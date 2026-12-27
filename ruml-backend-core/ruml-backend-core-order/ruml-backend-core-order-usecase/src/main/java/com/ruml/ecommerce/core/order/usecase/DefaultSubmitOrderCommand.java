package com.ruml.ecommerce.core.order.usecase;

import com.ruml.ecommerce.core.order.entity.OrderEntity;
import com.ruml.ecommerce.core.order.entity.OrderItem;
import com.ruml.ecommerce.core.order.entity.OrderItemCustomization;
import com.ruml.ecommerce.core.order.entity.readmodel.OrderReadModel;
import com.ruml.ecommerce.core.order.factory.request.SubmitOrderRequest;
import com.ruml.ecommerce.core.order.factory.request.SubmitOrderRequest.CartItemRequest;
import com.ruml.ecommerce.core.order.factory.request.SubmitOrderRequest.CustomizationRequest;
import com.ruml.ecommerce.core.order.factory.response.OrderResponse;
import com.ruml.ecommerce.core.order.identity.OrderId;
import com.ruml.ecommerce.core.order.port.OrderCatalogPort;
import com.ruml.ecommerce.core.order.port.OrderCatalogPort.CarFreshenerSnapshot;
import com.ruml.ecommerce.core.order.port.OrderCatalogPort.OfferItemSnapshot;
import com.ruml.ecommerce.core.order.port.OrderCatalogPort.OfferSnapshot;
import com.ruml.ecommerce.core.order.port.OrderPort;
import com.ruml.ecommerce.core.perfume.entity.PerfumeEntity;
import com.ruml.ecommerce.core.perfume.entity.ProductVariantEntity;
import com.ruml.ecommerce.core.perfume.identity.PerfumeId;
import com.ruml.ecommerce.core.perfume.port.PerfumePort;
import com.ruml.ecommerce.core.perfume.port.ProductVariantPort;
import com.ruml.ecommerce.core.shared.exception.DomainException;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContext;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContextHolder;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

public class DefaultSubmitOrderCommand implements SubmitOrderCommand {

    public static final String GUEST_PREFIX = "guest:";
    private static final BigDecimal TAX_RATE = BigDecimal.valueOf(0.15);

    private final OrderPort orderPort;
    private final PerfumePort perfumePort;
    private final ProductVariantPort variantPort;
    private final OrderCatalogPort catalogPort;

    public DefaultSubmitOrderCommand(
            OrderPort orderPort,
            PerfumePort perfumePort,
            ProductVariantPort variantPort,
            OrderCatalogPort catalogPort) {
        this.orderPort = orderPort;
        this.perfumePort = perfumePort;
        this.variantPort = variantPort;
        this.catalogPort = catalogPort;
    }

    @Override
    public OrderResponse execute(SubmitOrderRequest input) {
        if (input == null || input.items() == null || input.items().isEmpty()) {
            throw new DomainException("EMPTY_ORDER_ITEMS", "Order must contain at least one item");
        }

        List<OrderItem> items = input.items().stream()
                .map(this::resolveOrderItem)
                .collect(Collectors.toList());

        String customerId = resolveCustomerId();

        OrderEntity order = new OrderEntity(
                new OrderId(UUID.randomUUID().toString()),
                customerId,
                items,
                TAX_RATE
        );

        orderPort.save(order);

        OrderReadModel readModel = new OrderReadModel(
                order.getId().value(),
                order.getCustomerId(),
                order.getStatus(),
                order.getItems(),
                order.getSubtotal(),
                order.getTax(),
                order.getTotal()
        );
        return new OrderResponse(readModel);
    }

    private OrderItem resolveOrderItem(CartItemRequest req) {
        if (req == null) {
            throw new DomainException("INVALID_ORDER_ITEM", "Order item must not be null");
        }
        OrderItemCustomization customization = buildCustomization(req.customization());

        if (hasText(req.variantId())) {
            ProductVariantEntity variant = variantPort.findById(req.variantId().trim())
                    .filter(ProductVariantEntity::isActive)
                    .orElseThrow(() -> new DomainException(
                            "VARIANT_NOT_FOUND", "Variant not found: " + req.variantId()));
            assertAvailableStock(variant.getAvailableStock(), req.quantity(), variant.getSku());
            if (customization == null) {
                customization = new OrderItemCustomization(null, null, null, null, null, variant.getBottleId());
            }
            return new OrderItem(
                    variant.getPerfumeId(),
                    variant.getId(),
                    null,
                    null,
                    variant.getSku(),
                    req.quantity(),
                    variant.getPriceJod(),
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
            return new OrderItem(
                    null,
                    null,
                    cf.id(),
                    null,
                    "CF-" + cf.id(),
                    req.quantity(),
                    cf.price(),
                    customization);
        }

        if (hasText(req.offerId())) {
            OfferSnapshot offer = catalogPort.findOfferById(req.offerId().trim())
                    .filter(OfferSnapshot::isActive)
                    .orElseThrow(() -> new DomainException(
                            "OFFER_NOT_FOUND", "Offer not found: " + req.offerId()));
            if (offer.items() != null) {
                for (OfferItemSnapshot offerItem : offer.items()) {
                    ProductVariantEntity variant = variantPort.findById(offerItem.variantId())
                            .filter(ProductVariantEntity::isActive)
                            .orElseThrow(() -> new DomainException(
                                    "VARIANT_NOT_FOUND", "Bundle variant not found: " + offerItem.variantId()));
                    int required = Math.multiplyExact(offerItem.quantity(), req.quantity());
                    assertAvailableStock(variant.getAvailableStock(), required, variant.getSku());
                }
            }
            return new OrderItem(
                    null,
                    null,
                    null,
                    offer.id(),
                    "OFFER-" + offer.id(),
                    req.quantity(),
                    offer.price(),
                    customization);
        }

        if (hasText(req.perfumeId())) {
            String perfumeIdStr = req.perfumeId().trim();
            String bottleId = customization != null ? customization.getBottleId() : null;
            if (hasText(bottleId)) {
                Optional<ProductVariantEntity> matchedVariant =
                        variantPort.findActiveByPerfumeIdAndBottleId(perfumeIdStr, bottleId);
                if (matchedVariant.isPresent()) {
                    ProductVariantEntity variant = matchedVariant.get();
                    assertAvailableStock(variant.getAvailableStock(), req.quantity(), variant.getSku());
                    return new OrderItem(
                            variant.getPerfumeId(),
                            variant.getId(),
                            null,
                            null,
                            variant.getSku(),
                            req.quantity(),
                            variant.getPriceJod(),
                            customization);
                }
            }

            PerfumeEntity perfume = perfumePort.findById(new PerfumeId(perfumeIdStr))
                    .orElseThrow(() -> new DomainException(
                            "PERFUME_NOT_FOUND", "Perfume not found: " + perfumeIdStr));
            assertAvailableStock(perfume.getStockQuantity(), req.quantity(), perfume.getId().value());
            return new OrderItem(
                    perfume.getId().value(),
                    null,
                    null,
                    null,
                    null,
                    req.quantity(),
                    perfume.getPrice(),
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

    private String resolveCustomerId() {
        RequesterContext requester = RequesterContextHolder.getContext();
        if (requester != null && requester.userId() != null && !requester.userId().isBlank()) {
            return requester.userId();
        }
        return GUEST_PREFIX + UUID.randomUUID();
    }
}
