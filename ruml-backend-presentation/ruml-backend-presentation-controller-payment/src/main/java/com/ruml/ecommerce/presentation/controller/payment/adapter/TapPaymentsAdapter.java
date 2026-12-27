package com.ruml.ecommerce.presentation.controller.payment.adapter;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.ruml.ecommerce.core.payment.entity.PaymentIntentEntity;
import com.ruml.ecommerce.core.payment.port.PaymentGatewayPort;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Locale;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

@Component
public class TapPaymentsAdapter implements PaymentGatewayPort {

    private static final String DEFAULT_API_BASE_URL = "https://api.tap.company/v2";
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(10);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(15);
    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private static final HexFormat HEX_FORMAT = HexFormat.of();
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper()
            .setNodeFactory(JsonNodeFactory.withExactBigDecimals(true))
            .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION);

    private final String webhookSecret;
    private final String secretKey;
    private final String apiBaseUrl;
    private final String redirectUrl;
    private final String postUrl;
    private final HttpClient httpClient;

    public TapPaymentsAdapter(String webhookSecret) {
        this(webhookSecret, "", DEFAULT_API_BASE_URL, "", "", null, defaultHttpClient());
    }

    public TapPaymentsAdapter(String webhookSecret, Environment environment) {
        this(webhookSecret, "", DEFAULT_API_BASE_URL, "", "", environment, defaultHttpClient());
    }

    @Autowired
    public TapPaymentsAdapter(
            @Value("${payments.tap.webhook-secret:${TAP_WEBHOOK_SECRET:}}") String webhookSecret,
            @Value("${payments.tap.secret-key:${TAP_SECRET_KEY:}}") String secretKey,
            @Value("${payments.tap.api-base-url:${TAP_API_BASE_URL:" + DEFAULT_API_BASE_URL + "}}") String apiBaseUrl,
            @Value("${payments.tap.redirect-url:${TAP_REDIRECT_URL:}}") String redirectUrl,
            @Value("${payments.tap.post-url:${TAP_POST_URL:}}") String postUrl,
            Environment environment) {
        this(webhookSecret, secretKey, apiBaseUrl, redirectUrl, postUrl, environment, defaultHttpClient());
    }

    TapPaymentsAdapter(
            String webhookSecret,
            String secretKey,
            String apiBaseUrl,
            String redirectUrl,
            String postUrl,
            Environment environment,
            HttpClient httpClient) {
        boolean isTestProfile = environment != null
                && environment.acceptsProfiles(Profiles.of("test"));
        if ((webhookSecret == null || webhookSecret.isBlank()) && !isTestProfile) {
            throw new IllegalStateException(
                    "payments.tap.webhook-secret (TAP_WEBHOOK_SECRET) must be configured in non-test profiles");
        }
        this.webhookSecret = webhookSecret == null ? "" : webhookSecret;
        this.secretKey = secretKey == null ? "" : secretKey.trim();
        this.apiBaseUrl = normalizeBaseUrl(apiBaseUrl);
        this.redirectUrl = redirectUrl == null ? "" : redirectUrl.trim();
        this.postUrl = postUrl == null ? "" : postUrl.trim();
        this.httpClient = httpClient != null ? httpClient : defaultHttpClient();
    }

    @Override
    public String generatePaymentUrl(PaymentIntentEntity intent) {
        if (intent == null) {
            throw new IllegalArgumentException("Payment intent must not be null");
        }
        if (intent.getAmount() == null || intent.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Payment intent amount must be strictly positive");
        }
        if (intent.getCurrency() == null || intent.getCurrency().isBlank()) {
            throw new IllegalArgumentException("Payment intent currency must not be blank");
        }
        if (secretKey.isBlank()) {
            throw new IllegalStateException(
                    "payments.tap.secret-key (TAP_SECRET_KEY) must be configured to create Tap charges");
        }
        if (redirectUrl.isBlank()) {
            throw new IllegalStateException(
                    "payments.tap.redirect-url (TAP_REDIRECT_URL) must be configured to create Tap charges");
        }

        String requestBody;
        try {
            requestBody = OBJECT_MAPPER.writeValueAsString(buildChargePayload(intent));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize Tap charge request", e);
        }

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(apiBaseUrl + "/charges"))
                .timeout(REQUEST_TIMEOUT)
                .header("Authorization", "Bearer " + secretKey)
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(requestBody, StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> response;
        try {
            response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Tap Charges API request was interrupted", e);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to reach Tap Charges API", e);
        }

        int statusCode = response.statusCode();
        if (statusCode < 200 || statusCode >= 300) {
            throw new IllegalStateException("Tap Charges API returned HTTP " + statusCode);
        }

        return extractCheckoutUrl(response.body());
    }

    @Override
    public String createRefund(PaymentIntentEntity intent, BigDecimal amount, String reason) {
        if (intent == null) {
            throw new IllegalArgumentException("Payment intent must not be null");
        }
        if (intent.getGatewayTransactionId() == null || intent.getGatewayTransactionId().isBlank()) {
            throw new IllegalStateException("Cannot refund Tap payment without a gateway charge ID");
        }
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Refund amount must be strictly positive");
        }
        if (secretKey.isBlank()) {
            throw new IllegalStateException(
                    "payments.tap.secret-key (TAP_SECRET_KEY) must be configured to issue Tap refunds");
        }

        ObjectNode payload = OBJECT_MAPPER.createObjectNode();
        payload.put("charge_id", intent.getGatewayTransactionId());
        payload.put("amount", amount);
        payload.put("currency", intent.getCurrency().trim().toUpperCase(Locale.ROOT));
        payload.put("reason", (reason == null || reason.isBlank()) ? "requested_by_customer" : reason.trim());

        ObjectNode reference = payload.putObject("reference");
        if (intent.getOrderId() != null && !intent.getOrderId().isBlank()) {
            reference.put("merchant", intent.getOrderId());
        }

        String requestBody;
        try {
            requestBody = OBJECT_MAPPER.writeValueAsString(payload);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize Tap refund request", e);
        }

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(apiBaseUrl + "/refunds"))
                .timeout(REQUEST_TIMEOUT)
                .header("Authorization", "Bearer " + secretKey)
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(requestBody, StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> response;
        try {
            response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Tap Refunds API request was interrupted", e);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to reach Tap Refunds API", e);
        }

        int statusCode = response.statusCode();
        if (statusCode < 200 || statusCode >= 300) {
            throw new IllegalStateException("Tap Refunds API returned HTTP " + statusCode);
        }

        if (response.body() == null || response.body().isBlank()) {
            throw new IllegalStateException("Tap Refunds API returned an empty response body");
        }
        try {
            JsonNode root = OBJECT_MAPPER.readTree(response.body());
            String refundId = textOrNull(root, "id");
            if (refundId == null) {
                throw new IllegalStateException("Tap Refunds API response is missing refund id");
            }
            return refundId;
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Tap Refunds API returned invalid JSON", e);
        }
    }

    private ObjectNode buildChargePayload(PaymentIntentEntity intent) {
        ObjectNode payload = OBJECT_MAPPER.createObjectNode();
        payload.put("amount", intent.getAmount());
        payload.put("currency", intent.getCurrency().trim().toUpperCase(Locale.ROOT));
        payload.put("threeDSecure", true);
        payload.put("save_card", false);
        payload.put("customer_initiated", true);

        ObjectNode source = payload.putObject("source");
        source.put("id", "src_all");

        String paymentIntentId = intent.getId() != null ? intent.getId().value() : null;
        ObjectNode reference = payload.putObject("reference");
        if (paymentIntentId != null && !paymentIntentId.isBlank()) {
            reference.put("transaction", paymentIntentId);
        }
        if (intent.getOrderId() != null && !intent.getOrderId().isBlank()) {
            reference.put("order", intent.getOrderId());
        }
        if (intent.getIdempotencyKey() != null && !intent.getIdempotencyKey().isBlank()) {
            reference.put("idempotent", intent.getIdempotencyKey());
        }

        ObjectNode metadata = payload.putObject("metadata");
        if (intent.getOrderId() != null && !intent.getOrderId().isBlank()) {
            metadata.put("orderId", intent.getOrderId());
        }
        if (paymentIntentId != null && !paymentIntentId.isBlank()) {
            metadata.put("paymentIntentId", paymentIntentId);
        }

        ObjectNode redirect = payload.putObject("redirect");
        redirect.put("url", redirectUrl);

        if (!postUrl.isBlank()) {
            ObjectNode post = payload.putObject("post");
            post.put("url", postUrl);
        }

        return payload;
    }

    private String extractCheckoutUrl(String responseBody) {
        if (responseBody == null || responseBody.isBlank()) {
            throw new IllegalStateException("Tap Charges API returned an empty response body");
        }
        JsonNode root;
        try {
            root = OBJECT_MAPPER.readTree(responseBody);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Tap Charges API returned invalid JSON", e);
        }

        String checkoutUrl = textOrNull(root.path("transaction"), "url");
        if (checkoutUrl == null) {
            throw new IllegalStateException("Tap Charges API response is missing transaction.url");
        }

        URI uri;
        try {
            uri = URI.create(checkoutUrl);
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("Tap Charges API returned an invalid transaction.url", e);
        }
        if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null || uri.getHost().isBlank()) {
            throw new IllegalStateException("Tap Charges API returned a non-HTTPS checkout URL");
        }
        return checkoutUrl;
    }

    private static String normalizeBaseUrl(String rawBaseUrl) {
        String value = (rawBaseUrl == null || rawBaseUrl.isBlank()) ? DEFAULT_API_BASE_URL : rawBaseUrl.trim();
        while (value.endsWith("/")) {
            value = value.substring(0, value.length() - 1);
        }
        return value;
    }

    private static HttpClient defaultHttpClient() {
        return HttpClient.newBuilder()
                .connectTimeout(CONNECT_TIMEOUT)
                .build();
    }

    @Override
    public boolean verifyWebhookSignature(String payload, String signature) {
        if (webhookSecret.isBlank()
                || payload == null || payload.isBlank()
                || signature == null || signature.isBlank()) {
            return false;
        }

        String canonicalPayload = buildCanonicalPayload(payload);
        if (canonicalPayload == null) {
            return false;
        }

        byte[] providedHash;
        try {
            providedHash = HEX_FORMAT.parseHex(signature.trim());
        } catch (IllegalArgumentException e) {
            return false;
        }

        byte[] expectedHash = computeHmacSha256(canonicalPayload);
        return MessageDigest.isEqual(expectedHash, providedHash);
    }

    String buildCanonicalPayload(String rawPayload) {
        JsonNode root;
        try {
            root = OBJECT_MAPPER.readTree(rawPayload);
        } catch (JsonProcessingException e) {
            return null;
        }
        if (root == null || !root.isObject()) {
            return null;
        }

        String id = textOrNull(root, "id");
        String amount = textOrNull(root, "amount");
        String currency = textOrNull(root, "currency");
        String status = textOrNull(root, "status");
        if (id == null || amount == null || currency == null || status == null) {
            return null;
        }

        JsonNode reference = root.path("reference");
        String gatewayReference = textOrEmpty(reference, "gateway");
        String paymentReference = textOrEmpty(reference, "payment");

        String created = textOrEmpty(root.path("transaction"), "created");
        if (created.isEmpty()) {
            created = textOrEmpty(root, "created");
        }

        return "x_id" + id
                + "x_amount" + amount
                + "x_currency" + currency
                + "x_gateway_reference" + gatewayReference
                + "x_payment_reference" + paymentReference
                + "x_status" + status
                + "x_created" + created;
    }

    private byte[] computeHmacSha256(String canonicalPayload) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            SecretKeySpec keySpec = new SecretKeySpec(
                    webhookSecret.getBytes(StandardCharsets.UTF_8), HMAC_ALGORITHM);
            mac.init(keySpec);
            return mac.doFinal(canonicalPayload.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Failed to compute HMAC-SHA256 signature", e);
        }
    }

    private static String textOrNull(JsonNode parent, String field) {
        if (parent == null || parent.isMissingNode() || parent.isNull()) {
            return null;
        }
        JsonNode value = parent.get(field);
        if (value == null || value.isNull() || value.isContainerNode()) {
            return null;
        }
        String text = value.asText();
        return text.isBlank() ? null : text;
    }

    private static String textOrEmpty(JsonNode parent, String field) {
        if (parent == null || parent.isMissingNode() || parent.isNull()) {
            return "";
        }
        JsonNode value = parent.get(field);
        if (value == null || value.isNull() || value.isContainerNode()) {
            return "";
        }
        return value.asText();
    }
}
