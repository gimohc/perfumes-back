package com.ruml.ecommerce.presentation.controller.payment.adapter;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ruml.ecommerce.core.payment.entity.PaymentIntentEntity;
import com.ruml.ecommerce.core.payment.entity.PaymentIntentId;
import com.sun.net.httpserver.HttpServer;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.concurrent.atomic.AtomicReference;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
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

    @Test
    void generatePaymentUrlCallsTapChargesApiAndReturnsCheckoutUrl() throws Exception {
        AtomicReference<String> capturedAuth = new AtomicReference<>();
        AtomicReference<String> capturedPath = new AtomicReference<>();
        AtomicReference<String> capturedMethod = new AtomicReference<>();
        AtomicReference<String> capturedBody = new AtomicReference<>();

        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v2/charges", exchange -> {
            capturedAuth.set(exchange.getRequestHeaders().getFirst("Authorization"));
            capturedPath.set(exchange.getRequestURI().getPath());
            capturedMethod.set(exchange.getRequestMethod());
            capturedBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] resp = """
                    {
                      "id": "chg_LIVE123",
                      "status": "INITIATED",
                      "transaction": {
                        "url": "https://sandbox.payments.tap.company/test_gosell/v2/payment/tap_process.aspx?chg=chg_LIVE123"
                      }
                    }
                    """.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, resp.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(resp);
            }
        });
        server.start();
        try {
            String baseUrl = "http://127.0.0.1:" + server.getAddress().getPort() + "/v2/";
            TapPaymentsAdapter adapter = new TapPaymentsAdapter(
                    TEST_SECRET,
                    "sk_test_12345",
                    baseUrl,
                    "https://rumlparfum.jo/checkout?status=return",
                    "https://api.rumlparfum.jo/api/payments/webhook/tap",
                    null,
                    HttpClient.newHttpClient());

            PaymentIntentEntity intent = new PaymentIntentEntity(
                    new PaymentIntentId("pi_order_42"),
                    "ord_42",
                    new BigDecimal("95.50"),
                    "jod",
                    "idem-ord-42");

            String url = adapter.generatePaymentUrl(intent);
            assertEquals(
                    "https://sandbox.payments.tap.company/test_gosell/v2/payment/tap_process.aspx?chg=chg_LIVE123",
                    url);
            assertEquals("POST", capturedMethod.get());
            assertEquals("/v2/charges", capturedPath.get());
            assertEquals("Bearer sk_test_12345", capturedAuth.get());

            JsonNode req = new ObjectMapper().readTree(capturedBody.get());
            assertEquals(0, new BigDecimal("95.50").compareTo(req.path("amount").decimalValue()));
            assertEquals("JOD", req.path("currency").asText());
            assertEquals("src_all", req.path("source").path("id").asText());
            assertEquals("pi_order_42", req.path("reference").path("transaction").asText());
            assertEquals("ord_42", req.path("reference").path("order").asText());
            assertEquals("idem-ord-42", req.path("reference").path("idempotent").asText());
            assertEquals("ord_42", req.path("metadata").path("orderId").asText());
            assertEquals("pi_order_42", req.path("metadata").path("paymentIntentId").asText());
            assertEquals("https://rumlparfum.jo/checkout?status=return", req.path("redirect").path("url").asText());
            assertEquals("https://api.rumlparfum.jo/api/payments/webhook/tap", req.path("post").path("url").asText());
        } finally {
            server.stop(0);
        }
    }

    @Test
    void generatePaymentUrlOmitsPostUrlWhenNotConfigured() throws Exception {
        AtomicReference<String> capturedBody = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v2/charges", exchange -> {
            capturedBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] resp = "{\"id\":\"chg_1\",\"transaction\":{\"url\":\"https://sandbox.payments.tap.company/live\"}}"
                    .getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, resp.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(resp);
            }
        });
        server.start();
        try {
            String baseUrl = "http://127.0.0.1:" + server.getAddress().getPort() + "/v2";
            TapPaymentsAdapter adapter = new TapPaymentsAdapter(
                    TEST_SECRET,
                    "sk_test_12345",
                    baseUrl,
                    "https://rumlparfum.jo/checkout",
                    "",
                    null,
                    HttpClient.newHttpClient());

            PaymentIntentEntity intent = new PaymentIntentEntity(
                    new PaymentIntentId("pi_1"), "ord_1", new BigDecimal("50.00"), "JOD", "idem-1");

            assertEquals("https://sandbox.payments.tap.company/live", adapter.generatePaymentUrl(intent));
            JsonNode req = new ObjectMapper().readTree(capturedBody.get());
            assertNull(req.get("post"));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void generatePaymentUrlFailsFastWhenConfigMissing() {
        PaymentIntentEntity intent = new PaymentIntentEntity(
                new PaymentIntentId("pi_1"), "ord_1", new BigDecimal("50.00"), "JOD", "idem-1");

        TapPaymentsAdapter missingSecretKey = new TapPaymentsAdapter(TEST_SECRET);
        assertThrows(IllegalStateException.class, () -> missingSecretKey.generatePaymentUrl(intent));

        TapPaymentsAdapter missingRedirect = new TapPaymentsAdapter(
                TEST_SECRET, "sk_test_12345", "https://api.tap.company/v2", "", "", null, HttpClient.newHttpClient());
        assertThrows(IllegalStateException.class, () -> missingRedirect.generatePaymentUrl(intent));
        assertThrows(IllegalArgumentException.class, () -> missingRedirect.generatePaymentUrl(null));
    }

    @Test
    void generatePaymentUrlRejectsHttpErrorsMissingUrlAndNonHttpsUrl() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        AtomicReference<Integer> statusRef = new AtomicReference<>(401);
        AtomicReference<String> bodyRef = new AtomicReference<>("{\"errors\":[{\"code\":\"2107\"}]}");
        server.createContext("/v2/charges", exchange -> {
            byte[] resp = bodyRef.get().getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(statusRef.get(), resp.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(resp);
            }
        });
        server.start();
        try {
            String baseUrl = "http://127.0.0.1:" + server.getAddress().getPort() + "/v2";
            TapPaymentsAdapter adapter = new TapPaymentsAdapter(
                    TEST_SECRET,
                    "sk_test_secret",
                    baseUrl,
                    "https://rumlparfum.jo/checkout",
                    "",
                    null,
                    HttpClient.newHttpClient());
            PaymentIntentEntity intent = new PaymentIntentEntity(
                    new PaymentIntentId("pi_1"), "ord_1", new BigDecimal("50.00"), "JOD", "idem-1");

            IllegalStateException httpErr = assertThrows(
                    IllegalStateException.class, () -> adapter.generatePaymentUrl(intent));
            assertTrue(httpErr.getMessage().contains("401"));
            assertFalse(httpErr.getMessage().contains("sk_test_secret"));

            statusRef.set(200);
            bodyRef.set("{\"id\":\"chg_1\",\"transaction\":{}}");
            assertThrows(IllegalStateException.class, () -> adapter.generatePaymentUrl(intent));

            bodyRef.set("{\"id\":\"chg_1\",\"transaction\":{\"url\":\"http://insecure.example/pay\"}}");
            assertThrows(IllegalStateException.class, () -> adapter.generatePaymentUrl(intent));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void createRefundCallsTapRefundsApiAndReturnsRefundId() throws Exception {
        AtomicReference<String> capturedAuth = new AtomicReference<>();
        AtomicReference<String> capturedPath = new AtomicReference<>();
        AtomicReference<String> capturedBody = new AtomicReference<>();

        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v2/refunds", exchange -> {
            capturedAuth.set(exchange.getRequestHeaders().getFirst("Authorization"));
            capturedPath.set(exchange.getRequestURI().getPath());
            capturedBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] resp = "{\"id\":\"re_LIVE123\",\"status\":\"PENDING\"}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, resp.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(resp);
            }
        });
        server.start();
        try {
            String baseUrl = "http://127.0.0.1:" + server.getAddress().getPort() + "/v2";
            TapPaymentsAdapter adapter = new TapPaymentsAdapter(
                    TEST_SECRET, "sk_test_refund", baseUrl, "https://rumlparfum.jo/checkout", "",
                    null, HttpClient.newHttpClient());
            PaymentIntentEntity intent = new PaymentIntentEntity(
                    new PaymentIntentId("pi_ref_1"), "ord_ref_1", new BigDecimal("50.00"), "JOD", "idem-ref");
            intent.markAsSuccess("chg_REF123");

            String refundId = adapter.createRefund(intent, new BigDecimal("25.00"), "damaged_item");
            assertEquals("re_LIVE123", refundId);
            assertEquals("Bearer sk_test_refund", capturedAuth.get());
            assertEquals("/v2/refunds", capturedPath.get());
            JsonNode req = new ObjectMapper().readTree(capturedBody.get());
            assertEquals("chg_REF123", req.path("charge_id").asText());
            assertEquals(0, new BigDecimal("25.00").compareTo(req.path("amount").decimalValue()));
            assertEquals("JOD", req.path("currency").asText());
            assertEquals("damaged_item", req.path("reason").asText());
        } finally {
            server.stop(0);
        }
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
