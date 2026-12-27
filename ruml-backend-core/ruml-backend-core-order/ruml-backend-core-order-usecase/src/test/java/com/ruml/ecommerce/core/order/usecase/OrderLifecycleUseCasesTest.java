package com.ruml.ecommerce.core.order.usecase;

import com.ruml.ecommerce.core.inventory.usecase.InventoryService;
import com.ruml.ecommerce.core.order.entity.OrderEntity;
import com.ruml.ecommerce.core.order.entity.OrderItem;
import com.ruml.ecommerce.core.order.entity.OrderStatus;
import com.ruml.ecommerce.core.order.identity.OrderId;
import com.ruml.ecommerce.core.order.port.OrderPort;
import com.ruml.ecommerce.core.payment.entity.PaymentIntentEntity;
import com.ruml.ecommerce.core.payment.entity.PaymentIntentId;
import com.ruml.ecommerce.core.payment.entity.PaymentStatus;
import com.ruml.ecommerce.core.payment.port.PaymentGatewayPort;
import com.ruml.ecommerce.core.payment.port.PaymentIntentPort;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderLifecycleUseCasesTest {

    @Mock
    private OrderPort orderPort;

    @Mock
    private InventoryService inventoryService;

    @Mock
    private PaymentIntentPort paymentIntentPort;

    @Mock
    private PaymentGatewayPort paymentGatewayPort;

    private OrderEntity newOrder(String id) {
        OrderItem item = new OrderItem("perfume-1", 1, new BigDecimal("100.00"));
        return new OrderEntity(new OrderId(id), "cust-1", List.of(item), new BigDecimal("0.16"));
    }

    @Test
    void verifyCliqTransitionsToPaidAndDeductsReservedStock() {
        OrderEntity order = newOrder("ord-cliq");
        order.awaitCliqVerification("Ahmad Sender");
        when(orderPort.findById(new OrderId("ord-cliq"))).thenReturn(Optional.of(order));

        DefaultUpdateOrderStatusUseCase useCase = new DefaultUpdateOrderStatusUseCase(orderPort, inventoryService);
        OrderEntity result = useCase.verifyCliq("ord-cliq", "admin-1");

        assertEquals(OrderStatus.PAID, result.getStatus());
        verify(inventoryService).deductReserved("ord-cliq", "admin-1");
    }

    @Test
    void verifyCliqRejectsNonAwaitingOrders() {
        OrderEntity order = newOrder("ord-pending");
        when(orderPort.findById(new OrderId("ord-pending"))).thenReturn(Optional.of(order));

        DefaultUpdateOrderStatusUseCase useCase = new DefaultUpdateOrderStatusUseCase(orderPort, inventoryService);
        assertThrows(IllegalStateException.class, () -> useCase.verifyCliq("ord-pending", "admin-1"));
        verifyNoInteractions(inventoryService);
    }

    @Test
    void cancelOrderReleasesReservedStock() {
        OrderEntity order = newOrder("ord-cancel");
        when(orderPort.findById(new OrderId("ord-cancel"))).thenReturn(Optional.of(order));

        DefaultCancelOrderUseCase useCase = new DefaultCancelOrderUseCase(orderPort, inventoryService);
        OrderEntity cancelled = useCase.cancel("ord-cancel", "Changed mind", "cust-1");

        assertEquals(OrderStatus.CANCELLED, cancelled.getStatus());
        verify(inventoryService).releaseForOrder("ord-cancel", "Changed mind", "cust-1");
    }

    @Test
    void refundTapOrderCallsGatewayAndUpdatesIntentAndOrder() {
        OrderEntity order = newOrder("ord-tap");
        order.setPaymentMethod("TAP");
        order.markPaid();
        PaymentIntentEntity intent = new PaymentIntentEntity(
                new PaymentIntentId("pi-1"), "ord-tap", new BigDecimal("116.00"), "JOD", "idem-1");
        intent.markAsSuccess("chg_123");

        when(orderPort.findById(new OrderId("ord-tap"))).thenReturn(Optional.of(order));
        when(paymentIntentPort.findFirstByOrderIdOrderByCreatedAtDesc("ord-tap")).thenReturn(Optional.of(intent));
        when(paymentGatewayPort.createRefund(eq(intent), eq(new BigDecimal("116.00")), eq("Customer request")))
                .thenReturn("re_TAP999");

        DefaultRefundOrderUseCase useCase = new DefaultRefundOrderUseCase(
                orderPort, paymentIntentPort, paymentGatewayPort);
        OrderEntity refunded = useCase.refund("ord-tap", null, "Customer request");

        assertEquals(OrderStatus.REFUNDED, refunded.getStatus());
        assertEquals("re_TAP999", refunded.getRefundReference());
        assertEquals(PaymentStatus.REFUNDED, intent.getStatus());
        verify(paymentIntentPort).save(intent);
    }

    @Test
    void refundCliqOrderRecordsManualRefundWithoutCallingGateway() {
        OrderEntity order = newOrder("ord-cliq-ref");
        order.awaitCliqVerification("Sender Name");
        order.markPaid();

        when(orderPort.findById(new OrderId("ord-cliq-ref"))).thenReturn(Optional.of(order));
        when(paymentIntentPort.findFirstByOrderIdOrderByCreatedAtDesc("ord-cliq-ref")).thenReturn(Optional.empty());

        DefaultRefundOrderUseCase useCase = new DefaultRefundOrderUseCase(
                orderPort, paymentIntentPort, paymentGatewayPort);
        OrderEntity refunded = useCase.refund("ord-cliq-ref", new BigDecimal("50.00"), "Partial bank refund");

        assertEquals(OrderStatus.PARTIALLY_REFUNDED, refunded.getStatus());
        assertTrue(refunded.getRefundReference().startsWith("CLIQ-MANUAL-"));
        verifyNoInteractions(paymentGatewayPort);
    }
}
