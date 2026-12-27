package com.ruml.ecommerce.presentation.controller.payment;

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
import com.ruml.ecommerce.presentation.controller.payment.adapter.TapPaymentsAdapter;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PaymentWebhookControllerTest {

    private static final String TEST_SECRET = "tap-controller-test-secret-2026";
    private static final String VALID_PAYLOAD = """
            {
              "id": "chg_CTRL123",
              "amount": 45.50,
              "currency": "JOD",
              "reference": {
                "gateway": "gw_ctrl",
                "payment": "pi_ctrl_1"
              },
              "status": "CAPTURED",
              "transaction": {
                "created": "1735315200001"
              }
            }
            """;
    private static final String CANONICAL_STRING =
            "x_idchg_CTRL123"
                    + "x_amount45.50"
                    + "x_currencyJOD"
                    + "x_gateway_referencegw_ctrl"
                    + "x_payment_referencepi_ctrl_1"
                    + "x_statusCAPTURED"
                    + "x_created1735315200001";

    private static PaymentWebhookController createController(
            PaymentGatewayPort gatewayPort,
            PaymentIntentPort intentPort,
            OrderPort orderPort,
            InventoryService inventoryService) {
        TransactionTemplate txTemplate = mock(TransactionTemplate.class);
        doAnswer(invocation -> {
            Consumer<TransactionStatus> action = invocation.getArgument(0);
            action.accept(mock(TransactionStatus.class));
            return null;
        }).when(txTemplate).executeWithoutResult(any());
        return new PaymentWebhookController(gatewayPort, intentPort, orderPort, inventoryService, txTemplate);
    }

    private static OrderEntity pendingOrder(String orderId) {
        OrderItem item = new OrderItem(
                "perfume-1", "var-1", null, null, "SKU-1", 2, new BigDecimal("50.00"), null);
        return new OrderEntity(new OrderId(orderId), "cust-1", List.of(item), new BigDecimal("0.16"));
    }

    @Test
    void returnsUnauthorizedForMissingOrInvalidSignature() {
        TapPaymentsAdapter adapter = new TapPaymentsAdapter(TEST_SECRET);
        PaymentWebhookController controller = createController(
                adapter, mock(PaymentIntentPort.class), mock(OrderPort.class), mock(InventoryService.class));

        assertEquals(HttpStatus.UNAUTHORIZED, controller.handleTapWebhook(VALID_PAYLOAD, null).getStatusCode());
        assertEquals(HttpStatus.UNAUTHORIZED, controller.handleTapWebhook(VALID_PAYLOAD, "").getStatusCode());
        assertEquals(HttpStatus.UNAUTHORIZED, controller.handleTapWebhook(VALID_PAYLOAD, "bad-sig").getStatusCode());
        assertEquals(HttpStatus.UNAUTHORIZED, controller.handleTapWebhook("", "any-sig").getStatusCode());
        assertEquals(HttpStatus.UNAUTHORIZED, controller.handleTapWebhook(null, "any-sig").getStatusCode());
    }

    @Test
    void returnsUnauthorizedForTamperedPayload() {
        TapPaymentsAdapter adapter = new TapPaymentsAdapter(TEST_SECRET);
        PaymentWebhookController controller = createController(
                adapter, mock(PaymentIntentPort.class), mock(OrderPort.class), mock(InventoryService.class));
        String validSig = hmacSha256Hex(CANONICAL_STRING, TEST_SECRET);
        String tampered = VALID_PAYLOAD.replace("45.50", "0.01");

        ResponseEntity<Map<String, Object>> response = controller.handleTapWebhook(tampered, validSig);
        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
    }

    @Test
    void acceptsValidSignatureAndHandlesReplaysIdempotently() {
        TapPaymentsAdapter adapter = new TapPaymentsAdapter(TEST_SECRET);
        PaymentWebhookController controller = createController(
                adapter, mock(PaymentIntentPort.class), mock(OrderPort.class), mock(InventoryService.class));
        String validSig = hmacSha256Hex(CANONICAL_STRING, TEST_SECRET);

        ResponseEntity<Map<String, Object>> first = controller.handleTapWebhook(VALID_PAYLOAD, validSig);
        assertEquals(HttpStatus.OK, first.getStatusCode());
        assertNotNull(first.getBody());
        assertEquals(true, first.getBody().get("received"));
        assertEquals(false, first.getBody().get("duplicate"));
        assertEquals("chg_CTRL123", first.getBody().get("chargeId"));
        assertEquals("pi_ctrl_1", first.getBody().get("paymentIntentId"));

        ResponseEntity<Map<String, Object>> replay = controller.handleTapWebhook(VALID_PAYLOAD, validSig);
        assertEquals(HttpStatus.OK, replay.getStatusCode());
        assertNotNull(replay.getBody());
        assertEquals(true, replay.getBody().get("received"));
        assertEquals(true, replay.getBody().get("duplicate"));
    }

    @Test
    void returnsBadRequestWhenVerifiedPayloadMissingIdentifiers() {
        PaymentGatewayPort gatewayPort = mock(PaymentGatewayPort.class);
        when(gatewayPort.verifyWebhookSignature(anyString(), anyString())).thenReturn(true);
        PaymentWebhookController controller = createController(
                gatewayPort, mock(PaymentIntentPort.class), mock(OrderPort.class), mock(InventoryService.class));

        ResponseEntity<Map<String, Object>> response = controller.handleTapWebhook("{\"status\":\"CAPTURED\"}", "sig");
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().containsKey("detail"));
    }

    @Test
    void failedWebhookMarksIntentFailedCancelsOrderAndReleasesStockOnce() {
        TapPaymentsAdapter adapter = new TapPaymentsAdapter(TEST_SECRET);
        PaymentIntentPort intentPort = mock(PaymentIntentPort.class);
        OrderPort orderPort = mock(OrderPort.class);
        InventoryService inventoryService = mock(InventoryService.class);

        PaymentIntentEntity intent = new PaymentIntentEntity(
                new PaymentIntentId("pi_fail_1"), "ord_fail_1", new BigDecimal("45.50"), "JOD", "idem-1");
        OrderEntity order = pendingOrder("ord_fail_1");
        when(intentPort.findById(new PaymentIntentId("pi_fail_1"))).thenReturn(Optional.of(intent));
        when(orderPort.findById(new OrderId("ord_fail_1"))).thenReturn(Optional.of(order));

        String payload = """
                {
                  "id": "chg_FAIL123",
                  "amount": 45.50,
                  "currency": "JOD",
                  "reference": {
                    "gateway": "gw_fail",
                    "payment": "pi_fail_1"
                  },
                  "status": "FAILED",
                  "transaction": {
                    "created": "1735315200002"
                  }
                }
                """;
        String canonical = "x_idchg_FAIL123x_amount45.50x_currencyJODx_gateway_referencegw_fail"
                + "x_payment_referencepi_fail_1x_statusFAILEDx_created1735315200002";
        String sig = hmacSha256Hex(canonical, TEST_SECRET);

        PaymentWebhookController controller = createController(adapter, intentPort, orderPort, inventoryService);
        ResponseEntity<Map<String, Object>> first = controller.handleTapWebhook(payload, sig);
        assertEquals(HttpStatus.OK, first.getStatusCode());
        assertEquals(false, first.getBody().get("duplicate"));
        assertEquals(PaymentStatus.FAILED, intent.getStatus());
        assertEquals("chg_FAIL123", intent.getGatewayTransactionId());
        assertEquals(OrderStatus.PAYMENT_FAILED, order.getStatus());
        assertNull(order.getReservedUntil());
        verify(intentPort, times(1)).save(intent);
        verify(orderPort, times(1)).save(order);
        verify(inventoryService, times(1)).releaseForOrder("ord_fail_1", "PAYMENT_FAILED", "payment-webhook:tap");

        ResponseEntity<Map<String, Object>> replay = controller.handleTapWebhook(payload, sig);
        assertEquals(HttpStatus.OK, replay.getStatusCode());
        assertEquals(true, replay.getBody().get("duplicate"));
        verify(inventoryService, times(1)).releaseForOrder(anyString(), anyString(), anyString());
    }

    @Test
    void declinedWebhookWithoutIntentUsesOrderReferenceFallback() {
        PaymentGatewayPort gatewayPort = mock(PaymentGatewayPort.class);
        when(gatewayPort.verifyWebhookSignature(anyString(), anyString())).thenReturn(true);
        PaymentIntentPort intentPort = mock(PaymentIntentPort.class);
        OrderPort orderPort = mock(OrderPort.class);
        InventoryService inventoryService = mock(InventoryService.class);

        OrderEntity order = pendingOrder("ord_dec_1");
        when(orderPort.findById(new OrderId("ord_dec_1"))).thenReturn(Optional.of(order));

        String payload = """
                {
                  "id": "chg_DEC123",
                  "amount": 45.50,
                  "currency": "JOD",
                  "reference": {
                    "order": "ord_dec_1"
                  },
                  "status": "DECLINED"
                }
                """;
        PaymentWebhookController controller = createController(gatewayPort, intentPort, orderPort, inventoryService);
        ResponseEntity<Map<String, Object>> response = controller.handleTapWebhook(payload, "sig");

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(OrderStatus.PAYMENT_FAILED, order.getStatus());
        verify(inventoryService).releaseForOrder("ord_dec_1", "PAYMENT_DECLINED", "payment-webhook:tap");
    }

    @Test
    void capturedWebhookMarksIntentSuccessTransitionsOrderPaidAndDeductsStockOnce() {
        TapPaymentsAdapter adapter = new TapPaymentsAdapter(TEST_SECRET);
        PaymentIntentPort intentPort = mock(PaymentIntentPort.class);
        OrderPort orderPort = mock(OrderPort.class);
        InventoryService inventoryService = mock(InventoryService.class);

        PaymentIntentEntity intent = new PaymentIntentEntity(
                new PaymentIntentId("pi_ctrl_1"), "ord_paid_1", new BigDecimal("45.50"), "JOD", "idem-paid");
        OrderEntity order = pendingOrder("ord_paid_1");
        when(intentPort.findById(new PaymentIntentId("pi_ctrl_1"))).thenReturn(Optional.of(intent));
        when(orderPort.findById(new OrderId("ord_paid_1"))).thenReturn(Optional.of(order));

        String validSig = hmacSha256Hex(CANONICAL_STRING, TEST_SECRET);
        PaymentWebhookController controller = createController(adapter, intentPort, orderPort, inventoryService);

        ResponseEntity<Map<String, Object>> first = controller.handleTapWebhook(VALID_PAYLOAD, validSig);
        assertEquals(HttpStatus.OK, first.getStatusCode());
        assertEquals(false, first.getBody().get("duplicate"));
        assertEquals(PaymentStatus.SUCCESS, intent.getStatus());
        assertEquals("chg_CTRL123", intent.getGatewayTransactionId());
        assertEquals(OrderStatus.PAID, order.getStatus());
        assertNull(order.getReservedUntil());
        verify(intentPort, times(1)).save(intent);
        verify(orderPort, times(1)).save(order);
        verify(inventoryService, times(1)).deductReserved("ord_paid_1", "payment-webhook:tap");

        ResponseEntity<Map<String, Object>> replay = controller.handleTapWebhook(VALID_PAYLOAD, validSig);
        assertEquals(HttpStatus.OK, replay.getStatusCode());
        assertEquals(true, replay.getBody().get("duplicate"));
        verify(inventoryService, times(1)).deductReserved(anyString(), anyString());
    }

    @Test
    void failedWebhookDoesNotReleaseStockForAlreadySucceededPayment() {
        PaymentGatewayPort gatewayPort = mock(PaymentGatewayPort.class);
        when(gatewayPort.verifyWebhookSignature(anyString(), anyString())).thenReturn(true);
        PaymentIntentPort intentPort = mock(PaymentIntentPort.class);
        OrderPort orderPort = mock(OrderPort.class);
        InventoryService inventoryService = mock(InventoryService.class);

        PaymentIntentEntity intent = new PaymentIntentEntity(
                new PaymentIntentId("pi_ok_1"), "ord_ok_1", new BigDecimal("45.50"), "JOD", "idem-ok");
        intent.markAsSuccess("chg_OK123");
        when(intentPort.findById(new PaymentIntentId("pi_ok_1"))).thenReturn(Optional.of(intent));

        String payload = """
                {
                  "id": "chg_LATE_FAIL",
                  "reference": { "payment": "pi_ok_1" },
                  "status": "FAILED"
                }
                """;
        PaymentWebhookController controller = createController(gatewayPort, intentPort, orderPort, inventoryService);
        ResponseEntity<Map<String, Object>> response = controller.handleTapWebhook(payload, "sig");

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(PaymentStatus.SUCCESS, intent.getStatus());
        verify(intentPort, never()).save(any());
        verify(orderPort, never()).save(any());
        verify(inventoryService, never()).releaseForOrder(anyString(), anyString(), anyString());
    }

    private static String hmacSha256Hex(String data, String secret) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
