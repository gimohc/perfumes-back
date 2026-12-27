package com.ruml.ecommerce.core.order.entity;

import com.ruml.ecommerce.core.order.identity.OrderId;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class OrderPricingTest {

    @Test
    void calculatesSubtotalTaxAndTotalAcrossMultipleItems() {
        OrderItem perfume = new OrderItem("p-1", "v-1", null, null, "SKU-1", 2, new BigDecimal("65.00"), null);
        OrderItem freshener = new OrderItem(null, null, "cf-1", null, "CF-1", 10, new BigDecimal("4.50"), null);

        OrderEntity order = new OrderEntity(
                new OrderId("ord-price-1"),
                "cust-1",
                List.of(perfume, freshener),
                new BigDecimal("0.15"));

        assertEquals(0, new BigDecimal("175.00").compareTo(order.getSubtotal()));
        assertEquals(0, new BigDecimal("26.25").compareTo(order.getTax()));
        assertEquals(0, new BigDecimal("201.25").compareTo(order.getTotal()));
    }

    @Test
    void supportsZeroTaxRateWithoutAlteringSubtotal() {
        OrderItem item = new OrderItem("p-1", null, null, null, null, 3, new BigDecimal("40.00"), null);

        OrderEntity order = new OrderEntity(
                new OrderId("ord-price-2"),
                "cust-1",
                List.of(item),
                BigDecimal.ZERO);

        assertEquals(0, new BigDecimal("120.00").compareTo(order.getSubtotal()));
        assertEquals(0, BigDecimal.ZERO.compareTo(order.getTax()));
        assertEquals(0, new BigDecimal("120.00").compareTo(order.getTotal()));
    }

    @Test
    void rejectsNegativeTaxRateAndNullTaxRate() {
        OrderItem item = new OrderItem("p-1", null, null, null, null, 1, new BigDecimal("50.00"), null);

        assertThrows(IllegalArgumentException.class, () -> new OrderEntity(
                new OrderId("ord-price-3"), "cust-1", List.of(item), new BigDecimal("-0.05")));
        assertThrows(IllegalArgumentException.class, () -> new OrderEntity(
                new OrderId("ord-price-4"), "cust-1", List.of(item), null));
    }

    @Test
    void calculatesBundleOfferLineItemTotalFromQuantityAndUnitPrice() {
        OrderItem bundle = new OrderItem(null, null, null, "offer-duo", "OFFER-duo", 2, new BigDecimal("95.00"), null);
        assertEquals(0, new BigDecimal("190.00").compareTo(bundle.getTotalPrice()));
    }
}
