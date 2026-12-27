package com.ruml.ecommerce.presentation.controller.payment.adapter;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.ruml.ecommerce.core.payment.entity.PaymentIntentEntity;
import com.ruml.ecommerce.core.payment.port.PaymentGatewayPort;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

@Component
public class TapPaymentsAdapter implements PaymentGatewayPort {

    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private static final HexFormat HEX_FORMAT = HexFormat.of();
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper()
            .setNodeFactory(JsonNodeFactory.withExactBigDecimals(true))
            .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION);

    private final String webhookSecret;

    public TapPaymentsAdapter(String webhookSecret) {
        this(webhookSecret, null);
    }

    @Autowired
    public TapPaymentsAdapter(
            @Value("${payments.tap.webhook-secret:${TAP_WEBHOOK_SECRET:}}") String webhookSecret,
            Environment environment) {
        boolean isTestProfile = environment != null
                && environment.acceptsProfiles(Profiles.of("test"));
        if ((webhookSecret == null || webhookSecret.isBlank()) && !isTestProfile) {
            throw new IllegalStateException(
                    "payments.tap.webhook-secret (TAP_WEBHOOK_SECRET) must be configured in non-test profiles");
        }
        this.webhookSecret = webhookSecret == null ? "" : webhookSecret;
    }

    // Note: Full Tap Charges API creation is implemented in Phase 3 (Task 3.5).
    @Override
    public String generatePaymentUrl(PaymentIntentEntity intent) {
        return "https://checkout.tap.company/" + UUID.randomUUID();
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
