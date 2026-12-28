package com.ruml.ecommerce.core.order.usecase;

import com.ruml.ecommerce.core.inventory.usecase.InventoryService;
import com.ruml.ecommerce.core.inventory.usecase.InventoryService.ReservationItem;
import com.ruml.ecommerce.core.order.entity.OrderEntity;
import com.ruml.ecommerce.core.order.entity.OrderItem;
import com.ruml.ecommerce.core.order.entity.OrderStatus;
import com.ruml.ecommerce.core.order.factory.request.SubmitOrderRequest;
import com.ruml.ecommerce.core.order.factory.request.SubmitOrderRequest.CartItemRequest;
import com.ruml.ecommerce.core.order.factory.request.SubmitOrderRequest.CustomizationRequest;
import com.ruml.ecommerce.core.order.factory.response.OrderResponse;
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
import com.ruml.ecommerce.core.shared.port.EventPublisherPort;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContext;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContextHolder;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DefaultSubmitOrderCommandTest {

    @Mock
    private OrderPort orderPort;

    @Mock
    private PerfumePort perfumePort;

    @Mock
    private ProductVariantPort variantPort;

    @Mock
    private OrderCatalogPort catalogPort;

    @Mock
    private InventoryService inventoryService;

    @Mock
    private EventPublisherPort eventPublisher;

    @AfterEach
    void tearDown() {
        RequesterContextHolder.clearContext();
    }

    private DefaultSubmitOrderCommand command() {
        return new DefaultSubmitOrderCommand(orderPort, perfumePort, variantPort, catalogPort, inventoryService);
    }

    @Test
    void usesAuthoritativeCatalogPriceAndAuthenticatedRequesterId() {
        PerfumeId perfumeId = new PerfumeId("perfume-uuid-0001");
        PerfumeEntity perfume = new PerfumeEntity(
                perfumeId, "Royal Oud", new BigDecimal("95.00"), null, null, null, 20);
        when(perfumePort.findById(perfumeId)).thenReturn(Optional.of(perfume));

        RequesterContextHolder.setContext(new RequesterContext("buyer-a", Set.of("ROLE_CUSTOMER"), Locale.ENGLISH));

        SubmitOrderRequest request = new SubmitOrderRequest("spoofed-victim-id", List.of(new CartItemRequest("perfume-uuid-0001", 2)));
        OrderResponse response = command().execute(request);

        ArgumentCaptor<OrderEntity> captor = ArgumentCaptor.forClass(OrderEntity.class);
        verify(orderPort).saveAndFlush(captor.capture());
        OrderEntity saved = captor.getValue();

        assertEquals("buyer-a", saved.getCustomerId());
        assertEquals("buyer-a", response.order().customerId());
        assertEquals(OrderStatus.PENDING_PAYMENT, saved.getStatus());
        assertNotNull(saved.getReservedUntil());
        assertEquals(0, new BigDecimal("95.00").compareTo(saved.getItems().get(0).getUnitPrice()));
        assertEquals(0, new BigDecimal("190.00").compareTo(saved.getSubtotal()));
        assertEquals(0, new BigDecimal("0.00").compareTo(saved.getShippingFee()));
        assertEquals(0, new BigDecimal("30.40").compareTo(saved.getTax()));
        assertEquals(0, new BigDecimal("220.40").compareTo(saved.getTotal()));
        verifyNoInteractions(inventoryService);
    }

    @Test
    void resolvesVariantSkuAuthoritativePriceAndReservesInventory() {
        ProductVariantEntity variant = new ProductVariantEntity(
                "var-p1-50-amb", "perfume-uuid-0001", "50ml_amber", "RUML-OUD-50-AMB",
                50, new BigDecimal("65.00"), 10, 2, 5, true);
        when(variantPort.findAllByIdInForUpdate(List.of("var-p1-50-amb"))).thenReturn(List.of(variant));
        when(catalogPort.bottleExists("50ml_amber")).thenReturn(true);

        CustomizationRequest custom = new CustomizationRequest(
                "engraving-text", "Tariq", null, null, null, "50ml_amber");
        CartItemRequest reqItem = new CartItemRequest(null, "var-p1-50-amb", null, null, 2, custom);
        OrderResponse response = command().execute(new SubmitOrderRequest(null, List.of(reqItem)));

        OrderItem savedItem = response.order().items().get(0);
        assertEquals("var-p1-50-amb", savedItem.getVariantId());
        assertEquals("RUML-OUD-50-AMB", savedItem.getSku());
        assertEquals(0, new BigDecimal("65.00").compareTo(savedItem.getUnitPrice()));
        assertNotNull(savedItem.getCustomization());
        assertEquals("Tariq", savedItem.getCustomization().getEngravingText());
        assertEquals("50ml_amber", savedItem.getCustomization().getBottleId());

        verify(inventoryService).reserveForOrder(
                eq(response.order().orderId()),
                eq(List.of(new ReservationItem("var-p1-50-amb", 2, 1))),
                any());
    }

    @Test
    void propagatesOutOfStockFromInventoryService() {
        ProductVariantEntity variant = new ProductVariantEntity(
                "var-oos", "perfume-uuid-0001", "collector_gold", "RUML-OUD-COL-GLD",
                130, new BigDecimal("145.00"), 3, 3, 5, true);
        when(variantPort.findAllByIdInForUpdate(List.of("var-oos"))).thenReturn(List.of(variant));
        doThrow(new DomainException("OUT_OF_STOCK", "Insufficient stock"))
                .when(inventoryService).reserveForOrder(any(), anyList(), any());

        CartItemRequest reqItem = new CartItemRequest(null, "var-oos", null, null, 1, null);
        DomainException ex = assertThrows(DomainException.class,
                () -> command().execute(new SubmitOrderRequest(null, List.of(reqItem))));
        assertEquals("OUT_OF_STOCK", ex.getCode());
    }

    @Test
    void resolvesCarFreshenerWithMoqAndCustomImages() {
        when(catalogPort.findCarFreshenerById("cf_1"))
                .thenReturn(Optional.of(new CarFreshenerSnapshot("cf_1", new BigDecimal("15.00"), 10, 50, true)));

        CustomizationRequest custom = new CustomizationRequest(
                "sticker", null, "https://cdn.ruml.jo/front.png", "/images/back.png", "top-center", null);
        CartItemRequest tooFew = new CartItemRequest(null, null, "cf_1", null, 5, custom);
        DomainException moqEx = assertThrows(DomainException.class,
                () -> command().execute(new SubmitOrderRequest(null, List.of(tooFew))));
        assertEquals("MOQ_NOT_MET", moqEx.getCode());

        CartItemRequest valid = new CartItemRequest(null, null, "cf_1", null, 10, custom);
        OrderResponse response = command().execute(new SubmitOrderRequest(null, List.of(valid)));
        OrderItem item = response.order().items().get(0);
        assertEquals("cf_1", item.getCarFreshenerId());
        assertEquals("CF-cf_1", item.getSku());
        // 10+ car freshener volume tier applies 10% off 15.00 -> 13.50
        assertEquals(0, new BigDecimal("13.50").compareTo(item.getUnitPrice()));
        assertEquals(0, new BigDecimal("135.00").compareTo(item.getTotalPrice()));
        assertEquals("top-center", item.getCustomization().getHolePosition());
        assertEquals("https://cdn.ruml.jo/front.png", item.getCustomization().getFrontImageUrl());
    }

    @Test
    void passesBundleOfferComponentVariantsSortedToInventoryService() {
        when(catalogPort.findOfferById("bundle_duo"))
                .thenReturn(Optional.of(new OfferSnapshot(
                        "bundle_duo", new BigDecimal("95.00"), true,
                        List.of(
                                new OfferItemSnapshot("var-z", 1),
                                new OfferItemSnapshot("var-a", 2)))));
        ProductVariantEntity varZ = new ProductVariantEntity(
                "var-z", "perfume-uuid-0001", "100ml_obsidian", "SKU-Z",
                100, new BigDecimal("95.00"), 5, 0, 5, true);
        ProductVariantEntity varA = new ProductVariantEntity(
                "var-a", "perfume-uuid-0001", "50ml_amber", "SKU-A",
                50, new BigDecimal("65.00"), 5, 0, 5, true);
        when(variantPort.findAllByIdInForUpdate(List.of("var-a", "var-z")))
                .thenReturn(List.of(varA, varZ));

        CartItemRequest oneBundle = new CartItemRequest(null, null, null, "bundle_duo", 1, null);
        OrderResponse response = command().execute(new SubmitOrderRequest(null, List.of(oneBundle)));
        assertEquals("bundle_duo", response.order().items().get(0).getOfferId());
        assertEquals("OFFER-bundle_duo", response.order().items().get(0).getSku());

        verify(inventoryService).reserveForOrder(
                eq(response.order().orderId()),
                eq(List.of(
                        new ReservationItem("var-a", 2, 1),
                        new ReservationItem("var-z", 1, 1))),
                any());
    }

    @Test
    void marksGuestOrderWithNullCustomerIdAndIgnoresTamperedCustomerId() {
        PerfumeId perfumeId = new PerfumeId("perfume-uuid-0002");
        PerfumeEntity perfume = new PerfumeEntity(
                perfumeId, "Nour", new BigDecimal("120.00"), null, null, null, 10);
        when(perfumePort.findById(perfumeId)).thenReturn(Optional.of(perfume));

        PricingCalculationService pricingService = new PricingCalculationService(perfumePort, variantPort, catalogPort);
        DefaultSubmitOrderCommand cmd = new DefaultSubmitOrderCommand(
                orderPort, perfumePort, variantPort, catalogPort, inventoryService, pricingService, null, eventPublisher);

        OrderResponse response = cmd.execute(new SubmitOrderRequest(
                "victim-user",
                List.of(new CartItemRequest("perfume-uuid-0002", 1)),
                "JO",
                "Amman",
                "Amman",
                "Rainbow St",
                "Guest Buyer",
                "guest@example.com",
                "+962790000000",
                null,
                "JOD"));

        ArgumentCaptor<OrderEntity> captor = ArgumentCaptor.forClass(OrderEntity.class);
        verify(orderPort).saveAndFlush(captor.capture());
        OrderEntity saved = captor.getValue();

        assertNull(response.order().customerId());
        assertNull(saved.getCustomerId());
        assertNotEquals("victim-user", saved.getCustomerId());
        assertEquals("Guest Buyer", saved.getCustomerName());
        assertEquals("guest@example.com", saved.getCustomerEmail());
        assertEquals("+962790000000", saved.getCustomerPhone());
        verifyNoInteractions(eventPublisher);
    }

    @Test
    void throwsPerfumeNotFoundWhenCatalogIdDoesNotExist() {
        when(perfumePort.findById(new PerfumeId("missing"))).thenReturn(Optional.empty());

        DomainException ex = assertThrows(DomainException.class,
                () -> command().execute(new SubmitOrderRequest("c-1", List.of(new CartItemRequest("missing", 1)))));
        assertEquals("PERFUME_NOT_FOUND", ex.getCode());
        verifyNoInteractions(orderPort);
    }

    @Test
    void rejectsEmptyItemsAndNonPositiveQuantities() {
        DomainException emptyEx = assertThrows(DomainException.class,
                () -> command().execute(new SubmitOrderRequest("c-1", List.of())));
        assertEquals("EMPTY_ORDER_ITEMS", emptyEx.getCode());

        PerfumeId perfumeId = new PerfumeId("perfume-uuid-0001");
        PerfumeEntity perfume = new PerfumeEntity(
                perfumeId, "Royal Oud", new BigDecimal("95.00"), null, null, null, 20);
        when(perfumePort.findById(perfumeId)).thenReturn(Optional.of(perfume));

        assertThrows(IllegalArgumentException.class,
                () -> command().execute(new SubmitOrderRequest("c-1", List.of(new CartItemRequest("perfume-uuid-0001", -1)))));
        verifyNoInteractions(orderPort);
    }

    @Test
    void persistedOrderTotalsMatchQuoteTotalsIdentically() {
        PerfumeId perfumeId = new PerfumeId("perfume-uuid-0001");
        PerfumeEntity perfume = new PerfumeEntity(
                perfumeId, "Royal Oud", new BigDecimal("65.00"), null, null, null, 100);
        when(perfumePort.findById(perfumeId)).thenReturn(Optional.of(perfume));

        var storePricing = new OrderCatalogPort.StorePricingSnapshot(
                "JOD",
                new BigDecimal("150.00"),
                java.util.Map.of(
                        "jordan", java.util.Map.of(
                                "Amman", java.util.Map.of("fee", 3.00, "freeThreshold", 150.00),
                                "Irbid", java.util.Map.of("fee", 4.00, "freeThreshold", 150.00)),
                        "US", java.util.Map.of("fee", 25.00, "freeThreshold", 300.00)),
                new BigDecimal("0.1600"),
                false,
                new BigDecimal("1.4100"));
        when(catalogPort.findDefaultStorePricing()).thenReturn(Optional.of(storePricing));

        PricingCalculationService pricingService = new PricingCalculationService(perfumePort, variantPort, catalogPort);
        List<CartItemRequest> items = List.of(new CartItemRequest("perfume-uuid-0001", 2));

        var quote = pricingService.calculateQuote(items, "US", null, null, "USD");
        SubmitOrderRequest request = new SubmitOrderRequest(
                "cust-1", items, "US", null, "New York", "5th Ave",
                "Sara", "sara@example.com", "+15551234567", null, "USD");

        OrderResponse response = new DefaultSubmitOrderCommand(
                orderPort, perfumePort, variantPort, catalogPort, inventoryService, pricingService)
                .execute(request);

        ArgumentCaptor<OrderEntity> captor = ArgumentCaptor.forClass(OrderEntity.class);
        verify(orderPort).saveAndFlush(captor.capture());
        OrderEntity saved = captor.getValue();

        assertEquals(quote.subtotal(), saved.getSubtotal());
        assertEquals(quote.discountAmount(), saved.getDiscountAmount());
        assertEquals(quote.shippingFee(), saved.getShippingFee());
        assertEquals(quote.tax(), saved.getTax());
        assertEquals(quote.total(), saved.getTotal());
        assertEquals("US", saved.getCountry());
        assertEquals("New York", saved.getCity());
        assertEquals("Sara", saved.getCustomerName());
        assertEquals("sara@example.com", saved.getCustomerEmail());
        assertEquals(0, new BigDecimal("25.00").compareTo(saved.getShippingFee()));
        assertEquals(0, new BigDecimal("130.00").compareTo(saved.getSubtotal()));
        assertEquals(0, new BigDecimal("20.80").compareTo(saved.getTax()));
        assertEquals(0, new BigDecimal("175.80").compareTo(saved.getTotal()));
        assertEquals(response.order().total(), saved.getTotal());
    }
}
