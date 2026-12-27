package com.ruml.ecommerce.presentation.controller.payment;

import com.ruml.ecommerce.core.payment.port.PaymentGatewayPort;
import com.ruml.ecommerce.presentation.controller.payment.adapter.TapPaymentsAdapter;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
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

    @Test
    void returnsUnauthorizedForMissingOrInvalidSignature() {
        TapPaymentsAdapter adapter = new TapPaymentsAdapter(TEST_SECRET);
        PaymentWebhookController controller = new PaymentWebhookController(adapter);

        assertEquals(HttpStatus.UNAUTHORIZED, controller.handleTapWebhook(VALID_PAYLOAD, null).getStatusCode());
        assertEquals(HttpStatus.UNAUTHORIZED, controller.handleTapWebhook(VALID_PAYLOAD, "").getStatusCode());
        assertEquals(HttpStatus.UNAUTHORIZED, controller.handleTapWebhook(VALID_PAYLOAD, "bad-sig").getStatusCode());
        assertEquals(HttpStatus.UNAUTHORIZED, controller.handleTapWebhook("", "any-sig").getStatusCode());
        assertEquals(HttpStatus.UNAUTHORIZED, controller.handleTapWebhook(null, "any-sig").getStatusCode());
    }

    @Test
    void returnsUnauthorizedForTamperedPayload() {
        TapPaymentsAdapter adapter = new TapPaymentsAdapter(TEST_SECRET);
        PaymentWebhookController controller = new PaymentWebhookController(adapter);
        String validSig = hmacSha256Hex(CANONICAL_STRING, TEST_SECRET);
        String tampered = VALID_PAYLOAD.replace("45.50", "0.01");

        ResponseEntity<Map<String, Object>> response = controller.handleTapWebhook(tampered, validSig);
        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
    }

    @Test
    void acceptsValidSignatureAndHandlesReplaysIdempotently() {
        TapPaymentsAdapter adapter = new TapPaymentsAdapter(TEST_SECRET);
        PaymentWebhookController controller = new PaymentWebhookController(adapter);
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
        PaymentWebhookController controller = new PaymentWebhookController(gatewayPort);

        ResponseEntity<Map<String, Object>> response = controller.handleTapWebhook("{\"status\":\"CAPTURED\"}", "sig");
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().containsKey("detail"));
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
