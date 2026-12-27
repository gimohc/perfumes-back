package com.ruml.ecommerce.core.order.usecase;

import com.ruml.ecommerce.core.inventory.usecase.InventoryService;
import com.ruml.ecommerce.core.order.entity.OrderEntity;
import com.ruml.ecommerce.core.order.factory.request.SubmitOrderRequest;
import com.ruml.ecommerce.core.order.factory.request.SubmitOrderRequest.CartItemRequest;
import com.ruml.ecommerce.core.order.factory.response.CheckoutQuoteResponse;
import com.ruml.ecommerce.core.order.factory.response.OrderResponse;
import com.ruml.ecommerce.core.order.port.OrderCatalogPort;
import com.ruml.ecommerce.core.order.port.OrderPort;
import com.ruml.ecommerce.core.order.port.PromoCodePort;
import com.ruml.ecommerce.core.order.port.PromoCodePort.DiscountType;
import com.ruml.ecommerce.core.order.port.PromoCodePort.PromoCodeSnapshot;
import com.ruml.ecommerce.core.order.usecase.PromoService.PromoCalculation;
import com.ruml.ecommerce.core.perfume.entity.PerfumeEntity;
import com.ruml.ecommerce.core.perfume.identity.PerfumeId;
import com.ruml.ecommerce.core.perfume.port.PerfumePort;
import com.ruml.ecommerce.core.perfume.port.ProductVariantPort;
import com.ruml.ecommerce.core.shared.exception.DomainException;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContext;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContextHolder;
import java.math.BigDecimal;
import java.time.Instant;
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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PromoServiceTest {

    @Mock
    private PromoCodePort promoCodePort;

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

    @AfterEach
    void tearDown() {
        RequesterContextHolder.clearContext();
    }

    private PromoCodeSnapshot snapshot(
            String id,
            String code,
            DiscountType type,
            BigDecimal value,
            BigDecimal minOrder,
            Integer maxUses,
            int usedCount,
            Integer perUserLimit,
            Instant startsAt,
            Instant expiresAt,
            boolean active) {
        return new PromoCodeSnapshot(
                id, code, type, value, minOrder, maxUses, usedCount, perUserLimit, startsAt, expiresAt, active, false);
    }

    @Test
    void calculatesPercentageAndClampsFixedDiscountToSubtotal() {
        PromoService service = new PromoService(promoCodePort);
        when(promoCodePort.findByCodeIgnoreCase("WELCOME10")).thenReturn(Optional.of(
                snapshot("p-1", "WELCOME10", DiscountType.PERCENTAGE, new BigDecimal("10.00"),
                        BigDecimal.ZERO, 100, 0, 1, null, Instant.now().plusSeconds(3600), true)));

        PromoCalculation pct = service.validateAndCalculate("  welcome10 ", new BigDecimal("80.00"), "u-1", "a@b.com");
        assertEquals("WELCOME10", pct.code());
        assertEquals(new BigDecimal("8.00"), pct.discountAmount());
        assertEquals(new BigDecimal("72.00"), pct.discountedSubtotal());

        when(promoCodePort.findByCodeIgnoreCase("FLAT50")).thenReturn(Optional.of(
                snapshot("p-2", "FLAT50", DiscountType.FIXED, new BigDecimal("50.00"),
                        BigDecimal.ZERO, null, 0, null, null, null, true)));

        PromoCalculation clamped = service.validateAndCalculate("FLAT50", new BigDecimal("30.00"), null, null);
        assertEquals(new BigDecimal("30.00"), clamped.discountAmount());
        assertEquals(new BigDecimal("0.00"), clamped.discountedSubtotal());
    }

    @Test
    void rejectsStackingAndInvalidCodes() {
        PromoService service = new PromoService(promoCodePort);

        DomainException stacked = assertThrows(DomainException.class,
                () -> service.validateAndCalculate("CODE1,CODE2", new BigDecimal("100.00"), null, null));
        assertEquals("PROMO_STACKING_NOT_ALLOWED", stacked.getCode());

        DomainException spaced = assertThrows(DomainException.class,
                () -> service.validateAndCalculate("CODE1 CODE2", new BigDecimal("100.00"), null, null));
        assertEquals("PROMO_STACKING_NOT_ALLOWED", spaced.getCode());

        when(promoCodePort.findByCodeIgnoreCase("MISSING")).thenReturn(Optional.empty());
        DomainException missing = assertThrows(DomainException.class,
                () -> service.validateAndCalculate("missing", new BigDecimal("100.00"), null, null));
        assertEquals("PROMO_INVALID", missing.getCode());
    }

    @Test
    void rejectsInactiveNotStartedExpiredBelowMinimumExhaustedAndUserLimitReached() {
        PromoService service = new PromoService(promoCodePort);
        Instant now = Instant.now();

        when(promoCodePort.findByCodeIgnoreCase("OFF")).thenReturn(Optional.of(
                snapshot("1", "OFF", DiscountType.PERCENTAGE, new BigDecimal("10"), BigDecimal.ZERO, null, 0, null, null, null, false)));
        assertEquals("PROMO_INACTIVE", assertThrows(DomainException.class,
                () -> service.validateAndCalculate("OFF", new BigDecimal("100"), null, null)).getCode());

        when(promoCodePort.findByCodeIgnoreCase("FUTURE")).thenReturn(Optional.of(
                snapshot("2", "FUTURE", DiscountType.PERCENTAGE, new BigDecimal("10"), BigDecimal.ZERO, null, 0, null, now.plusSeconds(3600), null, true)));
        assertEquals("PROMO_NOT_STARTED", assertThrows(DomainException.class,
                () -> service.validateAndCalculate("FUTURE", new BigDecimal("100"), null, null)).getCode());

        when(promoCodePort.findByCodeIgnoreCase("OLD")).thenReturn(Optional.of(
                snapshot("3", "OLD", DiscountType.PERCENTAGE, new BigDecimal("10"), BigDecimal.ZERO, null, 0, null, null, now.minusSeconds(60), true)));
        assertEquals("PROMO_EXPIRED", assertThrows(DomainException.class,
                () -> service.validateAndCalculate("OLD", new BigDecimal("100"), null, null)).getCode());

        when(promoCodePort.findByCodeIgnoreCase("MIN50")).thenReturn(Optional.of(
                snapshot("4", "MIN50", DiscountType.FIXED, new BigDecimal("5"), new BigDecimal("50.00"), null, 0, null, null, null, true)));
        assertEquals("PROMO_MIN_ORDER_NOT_MET", assertThrows(DomainException.class,
                () -> service.validateAndCalculate("MIN50", new BigDecimal("49.99"), null, null)).getCode());

        when(promoCodePort.findByCodeIgnoreCase("MAXED")).thenReturn(Optional.of(
                snapshot("5", "MAXED", DiscountType.PERCENTAGE, new BigDecimal("10"), BigDecimal.ZERO, 2, 2, null, null, null, true)));
        assertEquals("PROMO_EXHAUSTED", assertThrows(DomainException.class,
                () -> service.validateAndCalculate("MAXED", new BigDecimal("100"), null, null)).getCode());

        when(promoCodePort.findByCodeIgnoreCase("ONCE")).thenReturn(Optional.of(
                snapshot("6", "ONCE", DiscountType.PERCENTAGE, new BigDecimal("10"), BigDecimal.ZERO, 100, 1, 1, null, null, true)));
        when(promoCodePort.countRedemptionsForUserOrEmail("6", "u-1", "a@b.com")).thenReturn(1L);
        assertEquals("PROMO_USER_LIMIT_REACHED", assertThrows(DomainException.class,
                () -> service.validateAndCalculate("ONCE", new BigDecimal("100"), "u-1", "a@b.com")).getCode());
    }

    @Test
    void returnsArabicValidationMessageWhenLocaleIsArabic() {
        RequesterContextHolder.setContext(new RequesterContext("u-ar", Set.of("ROLE_CUSTOMER"), Locale.forLanguageTag("ar")));
        PromoService service = new PromoService(promoCodePort);
        when(promoCodePort.findByCodeIgnoreCase("EXPIREDAR")).thenReturn(Optional.of(
                snapshot("p-ar", "EXPIREDAR", DiscountType.PERCENTAGE, new BigDecimal("10"),
                        BigDecimal.ZERO, null, 0, null, null, Instant.now().minusSeconds(60), true)));

        DomainException ex = assertThrows(DomainException.class,
                () -> service.validateAndCalculate("EXPIREDAR", new BigDecimal("100"), "u-ar", null));
        assertEquals("PROMO_EXPIRED", ex.getCode());
        assertTrue(ex.getMessage().contains("انتهت"));
    }

    @Test
    void recordRedemptionAtomicallyThrowsWhenExhausted() {
        PromoService service = new PromoService(promoCodePort);
        when(promoCodePort.incrementUsedCountAtomically(eq("p-1"), any())).thenReturn(false);

        DomainException ex = assertThrows(DomainException.class,
                () -> service.recordRedemptionAtomically("p-1", "ord-1", "u-1", "a@b.com", new BigDecimal("10.00")));
        assertEquals("PROMO_EXHAUSTED", ex.getCode());
    }

    @Test
    void quoteAndSubmittedOrderApplySame10PercentPromoAndRecordRedemption() {
        PromoService promoService = new PromoService(promoCodePort);
        PromoCodeSnapshot welcome = snapshot(
                "promo-1", "WELCOME-ABCD2345", DiscountType.PERCENTAGE, new BigDecimal("10.00"),
                BigDecimal.ZERO, 1, 0, 1, Instant.now().minusSeconds(60), Instant.now().plusSeconds(3600), true);
        when(promoCodePort.findByCodeIgnoreCase("WELCOME-ABCD2345")).thenReturn(Optional.of(welcome));
        when(promoCodePort.findByCodeIgnoreCaseForUpdate("WELCOME-ABCD2345")).thenReturn(Optional.of(welcome));
        when(promoCodePort.incrementUsedCountAtomically(eq("promo-1"), any())).thenReturn(true);

        PerfumeId pid = new PerfumeId("p-1");
        when(perfumePort.findById(pid)).thenReturn(Optional.of(
                new PerfumeEntity(pid, "Oud", new BigDecimal("100.00"), null, null, null, 20)));

        PricingCalculationService pricing = new PricingCalculationService(perfumePort, variantPort, catalogPort, promoService);
        List<CartItemRequest> items = List.of(new CartItemRequest("p-1", 1));

        CheckoutQuoteResponse quote = pricing.calculateQuote(items, "Jordan", "Amman", "welcome-abcd2345", "JOD");
        assertEquals("WELCOME-ABCD2345", quote.promoCode());
        assertEquals(new BigDecimal("100.00"), quote.subtotal());
        assertEquals(new BigDecimal("10.00"), quote.discountAmount());
        assertEquals(new BigDecimal("14.40"), quote.tax());
        assertEquals(new BigDecimal("3.00"), quote.shippingFee());
        assertEquals(new BigDecimal("107.40"), quote.total());

        DefaultSubmitOrderCommand submit = new DefaultSubmitOrderCommand(
                orderPort, perfumePort, variantPort, catalogPort, inventoryService, pricing, promoService);
        SubmitOrderRequest req = new SubmitOrderRequest(
                null, items, "Jordan", "Amman", "Amman", "Abdoun",
                "Tariq", "tariq@ruml.jo", "+962790001122", "WELCOME-ABCD2345", "JOD");

        OrderResponse res = submit.execute(req);

        ArgumentCaptor<OrderEntity> captor = ArgumentCaptor.forClass(OrderEntity.class);
        verify(orderPort).saveAndFlush(captor.capture());
        OrderEntity saved = captor.getValue();

        assertEquals(quote.discountAmount(), saved.getDiscountAmount());
        assertEquals(quote.tax(), saved.getTax());
        assertEquals(quote.total(), saved.getTotal());
        assertEquals(res.order().total(), saved.getTotal());

        verify(promoCodePort).incrementUsedCountAtomically(eq("promo-1"), any());
        verify(promoCodePort).recordRedemption(
                eq("promo-1"), eq(saved.getId().value()), eq(null), eq("tariq@ruml.jo"),
                eq(new BigDecimal("10.00")), any());
    }
}
