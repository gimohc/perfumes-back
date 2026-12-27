package com.ruml.ecommerce.core.order.entity;

import com.ruml.ecommerce.core.order.identity.OrderId;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
        assertEquals(new BigDecimal("95.00"), minItem.getTotalPrice());

        OrderItem maxItem = new OrderItem("p-2", 1000, new BigDecimal("10.50"));
        assertEquals(0, new BigDecimal("10500.00").compareTo(maxItem.getTotalPrice()));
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
    }
}
