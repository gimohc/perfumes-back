package com.ruml.ecommerce.core.order.usecase;

import com.ruml.ecommerce.core.order.factory.request.SubmitOrderRequest.CartItemRequest;
import com.ruml.ecommerce.core.order.factory.response.CheckoutQuoteResponse;
import com.ruml.ecommerce.core.order.port.OrderCatalogPort;
import com.ruml.ecommerce.core.order.port.OrderCatalogPort.CarFreshenerSnapshot;
import com.ruml.ecommerce.core.order.port.OrderCatalogPort.OfferSnapshot;
import com.ruml.ecommerce.core.order.port.OrderCatalogPort.StorePricingSnapshot;
import com.ruml.ecommerce.core.perfume.entity.PerfumeEntity;
import com.ruml.ecommerce.core.perfume.identity.PerfumeId;
import com.ruml.ecommerce.core.perfume.port.PerfumePort;
import com.ruml.ecommerce.core.perfume.port.ProductVariantPort;
import com.ruml.ecommerce.core.shared.exception.DomainException;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PricingCalculationServiceTest {

    @Mock
    private PerfumePort perfumePort;

    @Mock
    private ProductVariantPort variantPort;

    @Mock
    private OrderCatalogPort catalogPort;

    private PricingCalculationService service;

    @BeforeEach
    void setUp() {
        StorePricingSnapshot store = new StorePricingSnapshot(
                "JOD",
                new BigDecimal("150.00"),
                Map.of(
                        "jordan", Map.of(
                                "Amman", Map.of("fee", 3.00, "freeThreshold", 150.00),
                                "Irbid", Map.of("fee", 4.00, "freeThreshold", 150.00),
                                "Zarqa", Map.of("fee", 3.50, "freeThreshold", 150.00),
                                "Aqaba", Map.of("fee", 5.00, "freeThreshold", 150.00),
                                "default", Map.of("fee", 4.00, "freeThreshold", 150.00)),
                        "SA", Map.of("fee", 12.00, "freeThreshold", 200.00),
                        "AE", Map.of("fee", 12.00, "freeThreshold", 200.00),
                        "QA", Map.of("fee", 12.00, "freeThreshold", 200.00),
                        "US", Map.of("fee", 25.00, "freeThreshold", 300.00),
                        "OTHER", Map.of("fee", 20.00, "freeThreshold", 250.00),
                        "international", Map.of("fee", 20.00, "freeThreshold", 250.00)),
                new BigDecimal("0.1600"),
                false,
                new BigDecimal("1.4100"));
        lenient().when(catalogPort.findDefaultStorePricing()).thenReturn(Optional.of(store));
        service = new PricingCalculationService(perfumePort, variantPort, catalogPort);
    }

    @Test
    void calculatesRegionalShippingAndNoAmmanFallback() {
        PerfumeId id = new PerfumeId("p-1");
        when(perfumePort.findById(id)).thenReturn(Optional.of(
                new PerfumeEntity(id, "Oud", new BigDecimal("50.00"), null, null, null, 200)));
        List<CartItemRequest> items = List.of(new CartItemRequest("p-1", 1));

        CheckoutQuoteResponse amman = service.calculateQuote(items, "Jordan", "Amman", null, "JOD");
        assertEquals("JO", amman.region());
        assertEquals(new BigDecimal("3.00"), amman.shippingFee());
        assertEquals(new BigDecimal("150.00"), amman.freeShippingThreshold());
        assertEquals(new BigDecimal("100.00"), amman.amountRemainingForFreeShipping());
        assertEquals(new BigDecimal("8.00"), amman.tax());
        assertEquals(new BigDecimal("61.00"), amman.total());

        CheckoutQuoteResponse irbid = service.calculateQuote(items, "Jordan", "Irbid", null, "JOD");
        assertEquals(new BigDecimal("4.00"), irbid.shippingFee());
        assertEquals(new BigDecimal("62.00"), irbid.total());

        CheckoutQuoteResponse aqaba = service.calculateQuote(items, "Jordan", "Aqaba", null, "JOD");
        assertEquals(new BigDecimal("5.00"), aqaba.shippingFee());

        CheckoutQuoteResponse uae = service.calculateQuote(items, "UAE", null, null, "USD");
        assertEquals("AE", uae.region());
        assertEquals(new BigDecimal("12.00"), uae.shippingFee());
        assertEquals(new BigDecimal("200.00"), uae.freeShippingThreshold());
        assertEquals(new BigDecimal("150.00"), uae.amountRemainingForFreeShipping());
        assertEquals("JOD", uae.currency());
        assertEquals("USD", uae.displayCurrency());
        assertEquals(new BigDecimal("1.4100"), uae.exchangeRate());
        assertEquals(new BigDecimal("70.00"), uae.total());
        assertEquals(new BigDecimal("98.70"), uae.displayTotal());

        CheckoutQuoteResponse us = service.calculateQuote(items, "United States", null, null, "USD");
        assertEquals("US", us.region());
        assertEquals(new BigDecimal("25.00"), us.shippingFee());
        assertEquals(new BigDecimal("300.00"), us.freeShippingThreshold());
        assertEquals(new BigDecimal("83.00"), us.total());

        CheckoutQuoteResponse other = service.calculateQuote(items, "France", null, null, "USD");
        assertEquals("OTHER", other.region());
        assertEquals(new BigDecimal("20.00"), other.shippingFee());
        assertEquals(new BigDecimal("250.00"), other.freeShippingThreshold());
    }

    @Test
    void unlocksFreeShippingWhenThresholdMet() {
        PerfumeId id = new PerfumeId("p-1");
        when(perfumePort.findById(id)).thenReturn(Optional.of(
                new PerfumeEntity(id, "Oud", new BigDecimal("80.00"), null, null, null, 200)));

        CheckoutQuoteResponse quote = service.calculateQuote(
                List.of(new CartItemRequest("p-1", 2)), "Jordan", "Aqaba", null, "JOD");

        assertEquals(new BigDecimal("160.00"), quote.subtotal());
        assertEquals(new BigDecimal("0.00"), quote.shippingFee());
        assertEquals(new BigDecimal("0.00"), quote.amountRemainingForFreeShipping());
        assertEquals(new BigDecimal("25.60"), quote.tax());
        assertEquals(new BigDecimal("185.60"), quote.total());
    }

    @Test
    void appliesVolumePricingTiersForBulkCarFreshenersAndPerfumes() {
        when(catalogPort.findCarFreshenerById("cf-1"))
                .thenReturn(Optional.of(new CarFreshenerSnapshot("cf-1", new BigDecimal("10.00"), 10, 500, true)));

        CheckoutQuoteResponse cf10 = service.calculateQuote(
                List.of(new CartItemRequest(null, null, "cf-1", null, 10, null)),
                "Jordan", "Amman", null, "JOD");
        assertEquals(10, cf10.items().get(0).volumeDiscountPercent());
        assertEquals(new BigDecimal("9.00"), cf10.items().get(0).unitPrice());
        assertEquals(new BigDecimal("90.00"), cf10.subtotal());

        CheckoutQuoteResponse cf50 = service.calculateQuote(
                List.of(new CartItemRequest(null, null, "cf-1", null, 50, null)),
                "Jordan", "Amman", null, "JOD");
        assertEquals(15, cf50.items().get(0).volumeDiscountPercent());
        assertEquals(new BigDecimal("8.50"), cf50.items().get(0).unitPrice());
        assertEquals(new BigDecimal("425.00"), cf50.subtotal());

        CheckoutQuoteResponse cf100 = service.calculateQuote(
                List.of(new CartItemRequest(null, null, "cf-1", null, 100, null)),
                "Jordan", "Amman", null, "JOD");
        assertEquals(20, cf100.items().get(0).volumeDiscountPercent());
        assertEquals(new BigDecimal("8.00"), cf100.items().get(0).unitPrice());
        assertEquals(new BigDecimal("800.00"), cf100.subtotal());

        PerfumeId id = new PerfumeId("p-bulk");
        when(perfumePort.findById(id)).thenReturn(Optional.of(
                new PerfumeEntity(id, "Bulk Oud", new BigDecimal("100.00"), null, null, null, 500)));
        CheckoutQuoteResponse p50 = service.calculateQuote(
                List.of(new CartItemRequest("p-bulk", 50)), "SA", null, null, "USD");
        assertEquals(10, p50.items().get(0).volumeDiscountPercent());
        assertEquals(new BigDecimal("90.00"), p50.items().get(0).unitPrice());
        assertEquals(new BigDecimal("4500.00"), p50.subtotal());
        assertEquals(new BigDecimal("0.00"), p50.shippingFee());
    }

    @Test
    void doesNotStackVolumeDiscountOnBundleOffersAndRejectsEmptyItems() {
        when(catalogPort.findOfferById("offer-1"))
                .thenReturn(Optional.of(new OfferSnapshot("offer-1", new BigDecimal("95.00"), true, List.of())));

        CheckoutQuoteResponse quote = service.calculateQuote(
                List.of(new CartItemRequest(null, null, null, "offer-1", 10, null)),
                "Jordan", "Amman", "WELCOME10", "JOD");
        assertEquals(0, quote.items().get(0).volumeDiscountPercent());
        assertEquals(new BigDecimal("950.00"), quote.subtotal());
        assertEquals(new BigDecimal("0.00"), quote.discountAmount());
        assertEquals("WELCOME10", quote.promoCode());

        assertThrows(DomainException.class,
                () -> service.calculateQuote(List.of(), "Jordan", "Amman", null, "JOD"));
    }

    @Test
    void roundsFractionalVatHalfUpToTwoDecimals() {
        PerfumeId id = new PerfumeId("p-frac");
        when(perfumePort.findById(id)).thenReturn(Optional.of(
                new PerfumeEntity(id, "Amber", new BigDecimal("33.33"), null, null, null, 20)));

        // 33.33 * 0.16 = 5.3328 -> 5.33, shipping Irbid 4.00, total = 42.66
        CheckoutQuoteResponse quote = service.calculateQuote(
                List.of(new CartItemRequest("p-frac", 1)), "Jordan", "Irbid", null, "JOD");
        assertEquals(new BigDecimal("5.33"), quote.tax());
        assertEquals(new BigDecimal("4.00"), quote.shippingFee());
        assertEquals(new BigDecimal("42.66"), quote.total());
    }
}
