package com.ruml.ecommerce.presentation.controller.payment;

import com.ruml.ecommerce.core.order.entity.OrderEntity;
import com.ruml.ecommerce.core.order.entity.OrderItem;
import com.ruml.ecommerce.core.order.entity.OrderStatus;
import com.ruml.ecommerce.core.order.identity.OrderId;
import com.ruml.ecommerce.core.order.port.OrderPort;
import com.ruml.ecommerce.core.payment.entity.PaymentIntentEntity;
import com.ruml.ecommerce.core.payment.port.PaymentGatewayPort;
import com.ruml.ecommerce.core.payment.port.PaymentIntentPort;
import com.ruml.ecommerce.presentation.controller.payment.PaymentController.CreatePaymentIntentRequest;
import com.ruml.ecommerce.presentation.controller.payment.PaymentController.CreatePaymentIntentResponse;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PaymentControllerTest {

    private OrderEntity guestOrder(String id) {
        OrderItem item = new OrderItem("perfume-1", 10, new BigDecimal("15.00"));
        return new OrderEntity(new OrderId(id), "guest:abc", List.of(item), new BigDecimal("0.16"));
    }

    @Test
    void tapIntentPersistsIntentAndReturnsRedirectUrl() {
        OrderPort orderPort = mock(OrderPort.class);
        PaymentIntentPort intentPort = mock(PaymentIntentPort.class);
        PaymentGatewayPort gatewayPort = mock(PaymentGatewayPort.class);

        OrderEntity order = guestOrder("ord-tap-1");
        when(orderPort.findById(new OrderId("ord-tap-1"))).thenReturn(Optional.of(order));
        when(intentPort.findByIdempotencyKey("idem-tap-1")).thenReturn(Optional.empty());
        when(intentPort.save(any(PaymentIntentEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(gatewayPort.generatePaymentUrl(any(PaymentIntentEntity.class)))
                .thenReturn("https://sandbox.payments.tap.company/pay/chg_99");

        PaymentController controller = new PaymentController(orderPort, intentPort, gatewayPort);
        ResponseEntity<CreatePaymentIntentResponse> response = controller.createPaymentIntent(
                new CreatePaymentIntentRequest("ord-tap-1", "TAP", null), "idem-tap-1");

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("https://sandbox.payments.tap.company/pay/chg_99", response.getBody().redirectUrl());
        assertEquals("TAP", response.getBody().paymentMethod());
        verify(intentPort).save(any(PaymentIntentEntity.class));
    }

    @Test
    void cliqIntentTransitionsOrderToAwaitingVerification() {
        OrderPort orderPort = mock(OrderPort.class);
        PaymentIntentPort intentPort = mock(PaymentIntentPort.class);
        PaymentGatewayPort gatewayPort = mock(PaymentGatewayPort.class);

        OrderEntity order = guestOrder("ord-cliq-1");
        when(orderPort.findById(new OrderId("ord-cliq-1"))).thenReturn(Optional.of(order));

        PaymentController controller = new PaymentController(orderPort, intentPort, gatewayPort);
        ResponseEntity<CreatePaymentIntentResponse> response = controller.createPaymentIntent(
                new CreatePaymentIntentRequest("ord-cliq-1", "CLIQ", "Omar Khalid"), null);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(OrderStatus.AWAITING_CLIQ_VERIFICATION, order.getStatus());
        assertEquals("Omar Khalid", response.getBody().cliqSenderRef());
        assertThrows(IllegalArgumentException.class, () -> controller.createPaymentIntent(
                new CreatePaymentIntentRequest("ord-cliq-1", "CLIQ", " "), null));
    }
}
