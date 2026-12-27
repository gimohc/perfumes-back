package com.ruml.ecommerce.core.order.entity;

import com.ruml.ecommerce.core.order.identity.OrderId;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class OrderLifecycleStateMachineTest {

    private OrderEntity newOrder() {
        OrderItem item = new OrderItem("perfume-1", 1, new BigDecimal("100.00"));
        return new OrderEntity(new OrderId("ord-1"), "cust-1", List.of(item), new BigDecimal("0.16"));
    }

    @Test
    void happyPathCardOrderLifecycleTransitionsSucceed() {
        OrderEntity order = newOrder();
        assertEquals(OrderStatus.PENDING_PAYMENT, order.getStatus());

        order.markPaid();
        assertEquals(OrderStatus.PAID, order.getStatus());
        assertNull(order.getReservedUntil());

        order.startProcessing();
        assertEquals(OrderStatus.PROCESSING, order.getStatus());

        order.ship("Aramex", "ARX-998877");
        assertEquals(OrderStatus.SHIPPED, order.getStatus());
        assertEquals("Aramex", order.getCarrier());
        assertEquals("ARX-998877", order.getTrackingNumber());

        order.deliver();
        assertEquals(OrderStatus.DELIVERED, order.getStatus());

        order.refund(new BigDecimal("50.00"), "partial return", "re_1");
        assertEquals(OrderStatus.PARTIALLY_REFUNDED, order.getStatus());
        assertEquals(0, new BigDecimal("50.00").compareTo(order.getRefundedAmount()));

        order.refund(new BigDecimal("66.00"), "remaining refund", "re_2");
        assertEquals(OrderStatus.REFUNDED, order.getStatus());
        assertEquals(0, new BigDecimal("116.00").compareTo(order.getRefundedAmount()));
    }

    @Test
    void cliqOrderTransitionsToAwaitingVerificationThenPaidOrCancelled() {
        OrderEntity paidOrder = newOrder();
        paidOrder.awaitCliqVerification("Ahmad Al-Fayed");
        assertEquals(OrderStatus.AWAITING_CLIQ_VERIFICATION, paidOrder.getStatus());
        assertEquals("CLIQ", paidOrder.getPaymentMethod());
        assertEquals("Ahmad Al-Fayed", paidOrder.getCliqSenderRef());
        paidOrder.markPaid();
        assertEquals(OrderStatus.PAID, paidOrder.getStatus());

        OrderEntity cancelledOrder = newOrder();
        cancelledOrder.awaitCliqVerification("Tariq Ali");
        cancelledOrder.cancel();
        assertEquals(OrderStatus.CANCELLED, cancelledOrder.getStatus());
        assertNull(cancelledOrder.getReservedUntil());
    }

    @Test
    void illegalTransitionsThrowIllegalStateException() {
        OrderEntity cancelled = newOrder();
        cancelled.cancel();
        assertThrows(IllegalStateException.class, () -> cancelled.ship("DHL", "DHL-1"));
        assertThrows(IllegalStateException.class, cancelled::markPaid);
        assertThrows(IllegalStateException.class, cancelled::deliver);

        OrderEntity delivered = newOrder();
        delivered.markPaid();
        delivered.startProcessing();
        delivered.ship("Aramex", "ARX-1");
        delivered.deliver();
        assertThrows(IllegalStateException.class, () -> delivered.updateStatus(OrderStatus.PENDING_PAYMENT));
        assertThrows(IllegalStateException.class, delivered::cancel);

        OrderEntity unpaid = newOrder();
        assertThrows(IllegalStateException.class, unpaid::deliver);
        assertThrows(IllegalStateException.class, () -> unpaid.ship("Aramex", "ARX-1"));
        assertThrows(IllegalStateException.class, () -> unpaid.refund(BigDecimal.TEN, "oops", "re_x"));
    }

    @Test
    void shipRequiresCarrierAndTrackingNumber() {
        OrderEntity order = newOrder();
        order.markPaid();
        order.startProcessing();
        assertThrows(IllegalArgumentException.class, () -> order.ship("", "TRK-1"));
        assertThrows(IllegalArgumentException.class, () -> order.ship("Aramex", "  "));
        assertThrows(IllegalArgumentException.class, () -> order.updateStatus(OrderStatus.SHIPPED));
    }

    @Test
    void refundRejectsOverRefundAndZeroAmount() {
        OrderEntity order = newOrder();
        order.markPaid();
        assertThrows(IllegalArgumentException.class, () -> order.refund(BigDecimal.ZERO, "zero", "re_0"));
        assertThrows(IllegalArgumentException.class, () -> order.refund(new BigDecimal("200.00"), "too much", "re_1"));
    }
}
