package com.ruml.ecommerce.presentation.controller.payment.adapter;

import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class TapPaymentsAdapterTest {

    private static final String TEST_SECRET = "tap-test-webhook-secret-key-2026";
    private static final String WRONG_SECRET = "wrong-webhook-secret-key-9999";

    private static final String VALID_PAYLOAD = """
            {
              "id": "chg_TS02A123456",
              "amount": 100.00,
              "currency": "JOD",
              "reference": {
                "gateway": "gw_987",
                "payment": "pay_654"
              },
              "status": "CAPTURED",
              "transaction": {
                "created": "1735315200000"
              }
            }
            """;

    private static final String CANONICAL_STRING =
            "x_idchg_TS02A123456"
                    + "x_amount100.00"
                    + "x_currencyJOD"
                    + "x_gateway_referencegw_987"
                    + "x_payment_referencepay_654"
                    + "x_statusCAPTURED"
                    + "x_created1735315200000";

    @Test
    void validSignaturePassesForLowercaseAndUppercaseHex() {
        TapPaymentsAdapter adapter = new TapPaymentsAdapter(TEST_SECRET);
        String signature = hmacSha256Hex(CANONICAL_STRING, TEST_SECRET);

        assertEquals(CANONICAL_STRING, adapter.buildCanonicalPayload(VALID_PAYLOAD));
        assertTrue(adapter.verifyWebhookSignature(VALID_PAYLOAD, signature));
        assertTrue(adapter.verifyWebhookSignature(VALID_PAYLOAD, signature.toUpperCase()));
    }

    @Test
    void tamperedPayloadFailsVerification() {
        TapPaymentsAdapter adapter = new TapPaymentsAdapter(TEST_SECRET);
        String signature = hmacSha256Hex(CANONICAL_STRING, TEST_SECRET);

        String tamperedAmount = VALID_PAYLOAD.replace("100.00", "1.00");
        String tamperedStatus = VALID_PAYLOAD.replace("CAPTURED", "FAILED");
        String tamperedId = VALID_PAYLOAD.replace("chg_TS02A123456", "chg_EVIL000");

        assertFalse(adapter.verifyWebhookSignature(tamperedAmount, signature));
        assertFalse(adapter.verifyWebhookSignature(tamperedStatus, signature));
        assertFalse(adapter.verifyWebhookSignature(tamperedId, signature));
    }

    @Test
    void missingEmptyOrMalformedSignatureFailsVerification() {
        TapPaymentsAdapter adapter = new TapPaymentsAdapter(TEST_SECRET);

        assertFalse(adapter.verifyWebhookSignature(VALID_PAYLOAD, null));
        assertFalse(adapter.verifyWebhookSignature(VALID_PAYLOAD, ""));
        assertFalse(adapter.verifyWebhookSignature(VALID_PAYLOAD, "   "));
        assertFalse(adapter.verifyWebhookSignature(VALID_PAYLOAD, "not-valid-hex!"));
        assertFalse(adapter.verifyWebhookSignature(VALID_PAYLOAD, "abc"));
        assertFalse(adapter.verifyWebhookSignature(VALID_PAYLOAD, "00".repeat(16)));
    }

    @Test
    void wrongSecretFailsVerification() {
        TapPaymentsAdapter adapter = new TapPaymentsAdapter(TEST_SECRET);
        String signatureWithWrongSecret = hmacSha256Hex(CANONICAL_STRING, WRONG_SECRET);

        assertFalse(adapter.verifyWebhookSignature(VALID_PAYLOAD, signatureWithWrongSecret));
    }

    @Test
    void rawJsonHmacWithoutCanonicalFieldsFailsVerification() {
        TapPaymentsAdapter adapter = new TapPaymentsAdapter(TEST_SECRET);
        String rawJsonSignature = hmacSha256Hex(VALID_PAYLOAD, TEST_SECRET);

        assertFalse(adapter.verifyWebhookSignature(VALID_PAYLOAD, rawJsonSignature));
    }

    @Test
    void invalidOrIncompleteJsonPayloadFailsVerification() {
        TapPaymentsAdapter adapter = new TapPaymentsAdapter(TEST_SECRET);
        String signature = hmacSha256Hex(CANONICAL_STRING, TEST_SECRET);

        assertFalse(adapter.verifyWebhookSignature(null, signature));
        assertFalse(adapter.verifyWebhookSignature("", signature));
        assertFalse(adapter.verifyWebhookSignature("not-json", signature));
        assertFalse(adapter.verifyWebhookSignature("{\"id\":\"chg_1\"}", signature));
        assertFalse(adapter.verifyWebhookSignature(
                "{\"id\":\"chg_1\",\"amount\":10,\"amount\":1,\"currency\":\"JOD\",\"status\":\"CAPTURED\"}",
                signature));
    }

    @Test
    void blankSecretFailsFastInNonTestProfiles() {
        Environment prodEnv = mock(Environment.class);
        when(prodEnv.acceptsProfiles(any(Profiles.class))).thenReturn(false);
        Environment defaultEnv = mock(Environment.class);
        when(defaultEnv.acceptsProfiles(any(Profiles.class))).thenReturn(false);

        assertThrows(IllegalStateException.class, () -> new TapPaymentsAdapter("", prodEnv));
        assertThrows(IllegalStateException.class, () -> new TapPaymentsAdapter("   ", defaultEnv));
        assertThrows(IllegalStateException.class, () -> new TapPaymentsAdapter(""));
    }

    @Test
    void blankSecretAllowedInTestProfileButAlwaysRejectsWebhooks() {
        Environment testEnv = mock(Environment.class);
        when(testEnv.acceptsProfiles(any(Profiles.class))).thenReturn(true);
        TapPaymentsAdapter adapter = new TapPaymentsAdapter("", testEnv);

        String signature = hmacSha256Hex(CANONICAL_STRING, TEST_SECRET);
        assertFalse(adapter.verifyWebhookSignature(VALID_PAYLOAD, signature));
    }

    static String hmacSha256Hex(String data, String secret) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
