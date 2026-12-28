package com.ruml.ecommerce.core.order.entity;

import com.ruml.ecommerce.core.order.identity.OrderId;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class OrderItemAndEntityTest {

    @Test
    void orderItemRejectsInvalidQuantityAndPrice() {
        assertThrows(IllegalArgumentException.class, () -> new OrderItem("p-1", 0, BigDecimal.TEN));
        assertThrows(IllegalArgumentException.class, () -> new OrderItem("p-1", -3, BigDecimal.TEN));
        assertThrows(IllegalArgumentException.class, () -> new OrderItem("p-1", 1001, BigDecimal.TEN));
        assertThrows(IllegalArgumentException.class, () -> new OrderItem("p-1", 1, null));
        assertThrows(IllegalArgumentException.class, () -> new OrderItem("p-1", 1, BigDecimal.ZERO));
        assertThrows(IllegalArgumentException.class, () -> new OrderItem("p-1", 1, new BigDecimal("-5.00")));
        assertThrows(IllegalArgumentException.class, () -> new OrderItem(" ", 1, BigDecimal.TEN));
    }

    @Test
    void orderItemAcceptsValidBoundsAndComputesTotal() {
        OrderItem minItem = new OrderItem("p-1", 1, new BigDecimal("95.00"));
        assertNotNull(minItem.getId());
        assertEquals(new BigDecimal("95.00"), minItem.getTotalPrice());

        OrderItem maxItem = new OrderItem("p-2", 1000, new BigDecimal("10.50"));
        assertEquals(0, new BigDecimal("10500.00").compareTo(maxItem.getTotalPrice()));
    }

    @Test
    void orderItemSupportsVariantAndCustomizationValidation() {
        OrderItemCustomization custom = new OrderItemCustomization(
                "engraving-text",
                "For Ahmad",
                "https://cdn.ruml.jo/logo.png",
                "/images/back.png",
                "top-center",
                "100ml_obsidian");
        OrderItem item = new OrderItem(
                "perfume-1", "var-1", null, null, "RUML-OUD-100-OBS",
                2, new BigDecimal("95.00"), custom);

        assertEquals("var-1", item.getVariantId());
        assertEquals("RUML-OUD-100-OBS", item.getSku());
        assertEquals("For Ahmad", item.getCustomization().getEngravingText());

        assertThrows(IllegalArgumentException.class, () -> new OrderItemCustomization(
                "engraving-text", "1234567890123456789012345", null, null, null, null));
        assertThrows(IllegalArgumentException.class, () -> new OrderItemCustomization(
                "sticker", null, "javascript:alert(1)", null, null, null));
        assertThrows(IllegalArgumentException.class, () -> new OrderItemCustomization(
                "sticker", null, "http://insecure.example/img.png", null, null, null));
        assertThrows(IllegalArgumentException.class, () -> new OrderItemCustomization(
                "sticker", null, null, "//evil.example/img.png", null, null));
    }

    @Test
    void orderEntityRejectsNullOrEmptyItemsAndComputesTotals() {
        assertThrows(IllegalArgumentException.class,
                () -> new OrderEntity(new OrderId("o-1"), "c-1", null, new BigDecimal("0.15")));
        assertThrows(IllegalArgumentException.class,
                () -> new OrderEntity(new OrderId("o-1"), "c-1", List.of(), new BigDecimal("0.15")));
        assertThrows(IllegalArgumentException.class,
                () -> new OrderEntity(null, "c-1", List.of(new OrderItem("p-1", 1, BigDecimal.TEN)), new BigDecimal("0.15")));
        assertThrows(IllegalArgumentException.class,
                () -> new OrderEntity(new OrderId("o-1"), "", List.of(new OrderItem("p-1", 1, BigDecimal.TEN)), new BigDecimal("0.15")));

        List<OrderItem> mutableItems = new ArrayList<>();
        mutableItems.add(new OrderItem("p-1", 2, new BigDecimal("50.00")));
        OrderEntity order = new OrderEntity(new OrderId("o-1"), "c-1", mutableItems, new BigDecimal("0.15"));
        mutableItems.clear();

        assertEquals(1, order.getItems().size());
        assertEquals(0, new BigDecimal("100.00").compareTo(order.getSubtotal()));
        assertEquals(0, new BigDecimal("15.00").compareTo(order.getTax()));
        assertEquals(0, new BigDecimal("115.00").compareTo(order.getTotal()));

        OrderEntity guestOrder = new OrderEntity(
                new OrderId("o-guest"), null, List.of(new OrderItem("p-1", 1, new BigDecimal("50.00"))),
                "JOD", BigDecimal.ZERO, BigDecimal.ZERO, new BigDecimal("0.16"), false,
                "JO", "Amman", "Amman", "123 St", "Guest", "guest@example.com", "+962790000001");
        assertNull(guestOrder.getCustomerId());
        assertEquals("Guest", guestOrder.getCustomerName());
        assertEquals("guest@example.com", guestOrder.getCustomerEmail());
        assertEquals("+962790000001", guestOrder.getCustomerPhone());
    }
}
