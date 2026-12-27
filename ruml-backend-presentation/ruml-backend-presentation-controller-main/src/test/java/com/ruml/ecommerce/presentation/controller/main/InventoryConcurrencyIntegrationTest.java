package com.ruml.ecommerce.presentation.controller.main;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ruml.ecommerce.core.auth.dao.jpa.AuthRepository;
import com.ruml.ecommerce.core.auth.entity.AuthEntity;
import com.ruml.ecommerce.core.inventory.dao.jpa.InventoryMovementRepository;
import com.ruml.ecommerce.core.inventory.entity.InventoryMovementEntity;
import com.ruml.ecommerce.core.inventory.entity.InventoryMovementType;
import com.ruml.ecommerce.core.inventory.usecase.InventoryService;
import com.ruml.ecommerce.core.order.dao.jpa.OrderRepository;
import com.ruml.ecommerce.core.order.entity.OrderEntity;
import com.ruml.ecommerce.core.order.entity.OrderStatus;
import com.ruml.ecommerce.core.order.identity.OrderId;
import com.ruml.ecommerce.core.payment.dao.jpa.PaymentIntentRepository;
import com.ruml.ecommerce.core.payment.entity.PaymentIntentEntity;
import com.ruml.ecommerce.core.payment.entity.PaymentIntentId;
import com.ruml.ecommerce.core.payment.entity.PaymentStatus;
import com.ruml.ecommerce.core.perfume.dao.jpa.ProductVariantRepository;
import com.ruml.ecommerce.core.perfume.entity.ProductVariantEntity;
import jakarta.servlet.http.Cookie;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.MOCK,
        properties = {
                "security.jwt.secret=test-jwt-secret-key-at-least-32-bytes-long",
                "payments.tap.webhook-secret=test-tap-webhook-secret"
        }
)
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class InventoryConcurrencyIntegrationTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.liquibase.enabled", () -> "true");
        registry.add("spring.liquibase.contexts", () -> "dev");
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProductVariantRepository variantRepository;

    @Autowired
    private InventoryMovementRepository movementRepository;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private AuthRepository authRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private InventoryService inventoryService;

    @Autowired
    private InventoryExpiryScheduler expiryScheduler;

    @Autowired
    private PaymentIntentRepository paymentIntentRepository;

    private static final String TAP_WEBHOOK_SECRET = "test-tap-webhook-secret";

    private static final AtomicInteger IP_SEQ = new AtomicInteger(1);

    private static String nextIp() {
        int n = IP_SEQ.getAndIncrement();
        return "10.0." + ((n / 250) % 250) + "." + ((n % 250) + 1);
    }

    private Cookie registerAndLogin(String email, boolean makeAdmin) throws Exception {
        String registerPayload = """
                {"email":"%s","password":"StrongPassword123!","name":"Test User","phone":"+962790001122"}
                """.formatted(email);
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .with(req -> { req.setRemoteAddr(nextIp()); return req; })
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerPayload))
                .andExpect(status().isCreated())
                .andReturn();
        if (!makeAdmin) {
            return result.getResponse().getCookie("ruml_auth_token");
        }
        jdbcTemplate.update("UPDATE auths SET role = 'ADMIN' WHERE email = ?", email);
        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .with(req -> { req.setRemoteAddr(nextIp()); return req; })
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"StrongPassword123!"}
                                """.formatted(email)))
                .andExpect(status().isOk())
                .andReturn();
        return loginResult.getResponse().getCookie("ruml_auth_token");
    }

    private ProductVariantEntity createVariant(int stock) {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        return variantRepository.saveAndFlush(new ProductVariantEntity(
                "var-it-" + suffix,
                "perfume-uuid-0001",
                "100ml_obsidian",
                "SKU-IT-" + suffix,
                100,
                new BigDecimal("95.00"),
                stock,
                0,
                2,
                true));
    }

    @Test
    void tenConcurrentOrdersForStockThreeSucceedsForExactlyThree() throws Exception {
        ProductVariantEntity variant = createVariant(3);
        Cookie buyerCookie = registerAndLogin("conc-" + UUID.randomUUID() + "@ruml.jo", false);
        String payload = """
                {"items":[{"variantId":"%s","quantity":1}]}
                """.formatted(variant.getId());

        int threads = 10;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger succeeded = new AtomicInteger();
        AtomicInteger conflicts = new AtomicInteger();
        List<Future<Integer>> futures = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            futures.add(pool.submit(() -> {
                ready.countDown();
                start.await(10, TimeUnit.SECONDS);
                int status = mockMvc.perform(post("/api/orders")
                                .with(req -> { req.setRemoteAddr(nextIp()); return req; })
                                .cookie(buyerCookie)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(payload))
                        .andReturn()
                        .getResponse()
                        .getStatus();
                if (status == 200) {
                    succeeded.incrementAndGet();
                } else if (status == 409) {
                    conflicts.incrementAndGet();
                }
                return status;
            }));
        }

        assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
        start.countDown();

        for (Future<Integer> future : futures) {
            int code = future.get(30, TimeUnit.SECONDS);
            assertThat(code).isIn(200, 409);
        }
        pool.shutdown();

        assertThat(succeeded.get()).isEqualTo(3);
        assertThat(conflicts.get()).isEqualTo(7);

        ProductVariantEntity after = variantRepository.findById(variant.getId()).orElseThrow();
        assertThat(after.getStockQuantity()).isEqualTo(3);
        assertThat(after.getReservedQuantity()).isEqualTo(3);
        assertThat(after.getAvailableStock()).isEqualTo(0);

        List<InventoryMovementEntity> movements =
                movementRepository.findByVariantIdOrderByCreatedAtDesc(variant.getId());
        assertThat(movements).hasSize(3);
        assertThat(movements).allSatisfy(m -> {
            assertThat(m.getType()).isEqualTo(InventoryMovementType.RESERVE);
            assertThat(m.getDelta()).isEqualTo(-1);
        });
    }

    @Test
    void cancellingOrderRestoresAvailableStockAndLogsReleaseMovement() throws Exception {
        ProductVariantEntity variant = createVariant(5);
        Cookie adminCookie = registerAndLogin("admin-cancel-" + UUID.randomUUID() + "@ruml.jo", true);
        String payload = """
                {"items":[{"variantId":"%s","quantity":2}]}
                """.formatted(variant.getId());

        MvcResult createResult = mockMvc.perform(post("/api/orders")
                        .with(req -> { req.setRemoteAddr(nextIp()); return req; })
                        .cookie(adminCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode created = objectMapper.readTree(createResult.getResponse().getContentAsString());
        String orderId = created.path("order").path("orderId").asText();
        assertThat(created.path("order").path("status").asText()).isEqualTo("PENDING_PAYMENT");

        ProductVariantEntity reserved = variantRepository.findById(variant.getId()).orElseThrow();
        assertThat(reserved.getAvailableStock()).isEqualTo(3);
        assertThat(reserved.getReservedQuantity()).isEqualTo(2);

        Cookie xsrfCookie = createResult.getResponse().getCookie("XSRF-TOKEN");
        assertThat(xsrfCookie).isNotNull();

        mockMvc.perform(patch("/api/admin/orders/" + orderId + "/status")
                        .cookie(adminCookie, xsrfCookie)
                        .header("X-XSRF-TOKEN", xsrfCookie.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"CANCELLED"}
                                """))
                .andExpect(status().isOk());

        // Calling release again must remain idempotent.
        inventoryService.releaseForOrder(orderId, "Duplicate release test");

        ProductVariantEntity restored = variantRepository.findById(variant.getId()).orElseThrow();
        assertThat(restored.getStockQuantity()).isEqualTo(5);
        assertThat(restored.getReservedQuantity()).isEqualTo(0);
        assertThat(restored.getAvailableStock()).isEqualTo(5);

        List<InventoryMovementEntity> releases =
                movementRepository.findByOrderIdAndType(orderId, InventoryMovementType.RELEASE);
        assertThat(releases).hasSize(1);
        assertThat(releases.get(0).getDelta()).isEqualTo(2);
    }

    @Test
    void expiredPendingPaymentOrderIsCancelledAndStockReleased() throws Exception {
        ProductVariantEntity variant = createVariant(4);
        Cookie buyerCookie = registerAndLogin("exp-" + UUID.randomUUID() + "@ruml.jo", false);
        String payload = """
                {"items":[{"variantId":"%s","quantity":2}]}
                """.formatted(variant.getId());

        MvcResult createResult = mockMvc.perform(post("/api/orders")
                        .with(req -> { req.setRemoteAddr(nextIp()); return req; })
                        .cookie(buyerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andReturn();

        String orderId = objectMapper.readTree(createResult.getResponse().getContentAsString())
                .path("order").path("orderId").asText();

        OrderEntity order = orderRepository.findById(new OrderId(orderId)).orElseThrow();
        assertThat(order.getStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);
        assertThat(order.getReservedUntil()).isNotNull();

        jdbcTemplate.update(
                "UPDATE orders SET reserved_until = ? WHERE id = ?",
                Timestamp.from(Instant.now().minusSeconds(1860)),
                orderId);

        int cancelled = expiryScheduler.releaseExpiredOrders();
        assertThat(cancelled).isGreaterThanOrEqualTo(1);

        OrderEntity afterOrder = orderRepository.findById(new OrderId(orderId)).orElseThrow();
        assertThat(afterOrder.getStatus()).isEqualTo(OrderStatus.CANCELLED);

        ProductVariantEntity afterVariant = variantRepository.findById(variant.getId()).orElseThrow();
        assertThat(afterVariant.getStockQuantity()).isEqualTo(4);
        assertThat(afterVariant.getReservedQuantity()).isEqualTo(0);
        assertThat(afterVariant.getAvailableStock()).isEqualTo(4);

        List<InventoryMovementEntity> releases =
                movementRepository.findByOrderIdAndType(orderId, InventoryMovementType.RELEASE);
        assertThat(releases).hasSize(1);
        assertThat(releases.get(0).getDelta()).isEqualTo(2);
        assertThat(releases.get(0).getReason()).isEqualTo("RESERVATION_EXPIRED");
    }

    @Test
    void deductReservedConvertsReservationToSoldIdempotently() throws Exception {
        ProductVariantEntity variant = createVariant(5);
        Cookie buyerCookie = registerAndLogin("deduct-" + UUID.randomUUID() + "@ruml.jo", false);
        String payload = """
                {"items":[{"variantId":"%s","quantity":2}]}
                """.formatted(variant.getId());

        MvcResult createResult = mockMvc.perform(post("/api/orders")
                        .with(req -> { req.setRemoteAddr(nextIp()); return req; })
                        .cookie(buyerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andReturn();

        String orderId = objectMapper.readTree(createResult.getResponse().getContentAsString())
                .path("order").path("orderId").asText();

        inventoryService.deductReserved(orderId, "payment-webhook");
        inventoryService.deductReserved(orderId, "payment-webhook");

        ProductVariantEntity after = variantRepository.findById(variant.getId()).orElseThrow();
        assertThat(after.getStockQuantity()).isEqualTo(3);
        assertThat(after.getReservedQuantity()).isEqualTo(0);
        assertThat(after.getAvailableStock()).isEqualTo(3);

        List<InventoryMovementEntity> deducts =
                movementRepository.findByOrderIdAndType(orderId, InventoryMovementType.DEDUCT);
        assertThat(deducts).hasSize(1);
        assertThat(deducts.get(0).getDelta()).isEqualTo(-2);
    }

    @Test
    void reversedMultiSkuOrdersDoNotDeadlock() throws Exception {
        ProductVariantEntity varA = createVariant(10);
        ProductVariantEntity varB = createVariant(10);
        Cookie buyerCookie = registerAndLogin("multi-" + UUID.randomUUID() + "@ruml.jo", false);

        String orderAB = """
                {"items":[{"variantId":"%s","quantity":1},{"variantId":"%s","quantity":1}]}
                """.formatted(varA.getId(), varB.getId());
        String orderBA = """
                {"items":[{"variantId":"%s","quantity":1},{"variantId":"%s","quantity":1}]}
                """.formatted(varB.getId(), varA.getId());

        int threads = 6;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> futures = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            String body = (i % 2 == 0) ? orderAB : orderBA;
            futures.add(pool.submit(() -> {
                ready.countDown();
                start.await(10, TimeUnit.SECONDS);
                return mockMvc.perform(post("/api/orders")
                                .with(req -> { req.setRemoteAddr(nextIp()); return req; })
                                .cookie(buyerCookie)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body))
                        .andReturn()
                        .getResponse()
                        .getStatus();
            }));
        }

        assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
        start.countDown();
        for (Future<Integer> future : futures) {
            assertThat(future.get(30, TimeUnit.SECONDS)).isEqualTo(200);
        }
        pool.shutdown();

        assertThat(variantRepository.findById(varA.getId()).orElseThrow().getReservedQuantity()).isEqualTo(6);
        assertThat(variantRepository.findById(varB.getId()).orElseThrow().getReservedQuantity()).isEqualTo(6);
    }

    @Test
    void failedAndDeclinedPaymentWebhooksCancelOrderAndReleaseStock() throws Exception {
        assertPaymentFailureWebhookReleasesStock("FAILED", 5, 2);
        assertPaymentFailureWebhookReleasesStock("DECLINED", 4, 1);
    }

    private void assertPaymentFailureWebhookReleasesStock(String failureStatus, int initialStock, int qty)
            throws Exception {
        ProductVariantEntity variant = createVariant(initialStock);
        Cookie buyerCookie = registerAndLogin("payfail-" + UUID.randomUUID() + "@ruml.jo", false);
        String orderPayload = """
                {"items":[{"variantId":"%s","quantity":%d}]}
                """.formatted(variant.getId(), qty);

        MvcResult createResult = mockMvc.perform(post("/api/orders")
                        .with(req -> { req.setRemoteAddr(nextIp()); return req; })
                        .cookie(buyerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderPayload))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode created = objectMapper.readTree(createResult.getResponse().getContentAsString());
        String orderId = created.path("order").path("orderId").asText();
        BigDecimal total = new BigDecimal(created.path("order").path("total").asText());

        String intentId = "pi-" + UUID.randomUUID();
        paymentIntentRepository.saveAndFlush(new PaymentIntentEntity(
                new PaymentIntentId(intentId), orderId, total, "JOD", "idem-" + UUID.randomUUID()));

        ProductVariantEntity reserved = variantRepository.findById(variant.getId()).orElseThrow();
        assertThat(reserved.getAvailableStock()).isEqualTo(initialStock - qty);
        assertThat(reserved.getReservedQuantity()).isEqualTo(qty);

        String chargeId = "chg_" + UUID.randomUUID().toString().substring(0, 12);
        String gatewayRef = "gw_" + UUID.randomUUID().toString().substring(0, 8);
        String createdTs = "1735315200099";
        String amountStr = total.setScale(2).toPlainString();
        String webhookPayload = """
                {
                  "id": "%s",
                  "amount": %s,
                  "currency": "JOD",
                  "reference": {
                    "gateway": "%s",
                    "payment": "%s",
                    "order": "%s"
                  },
                  "metadata": {
                    "paymentIntentId": "%s",
                    "orderId": "%s"
                  },
                  "status": "%s",
                  "transaction": {
                    "created": "%s"
                  }
                }
                """.formatted(chargeId, amountStr, gatewayRef, intentId, orderId, intentId, orderId,
                failureStatus, createdTs);
        String canonical = "x_id" + chargeId
                + "x_amount" + amountStr
                + "x_currencyJOD"
                + "x_gateway_reference" + gatewayRef
                + "x_payment_reference" + intentId
                + "x_status" + failureStatus
                + "x_created" + createdTs;
        String signature = hmacSha256Hex(canonical, TAP_WEBHOOK_SECRET);

        mockMvc.perform(post("/api/payments/webhook/tap")
                        .with(req -> { req.setRemoteAddr(nextIp()); return req; })
                        .header("hashstring", signature)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(webhookPayload))
                .andExpect(status().isOk());

        // Replay must remain idempotent with no duplicate RELEASE row.
        mockMvc.perform(post("/api/payments/webhook/tap")
                        .with(req -> { req.setRemoteAddr(nextIp()); return req; })
                        .header("hashstring", signature)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(webhookPayload))
                .andExpect(status().isOk());

        PaymentIntentEntity updatedIntent =
                paymentIntentRepository.findById(new PaymentIntentId(intentId)).orElseThrow();
        assertThat(updatedIntent.getStatus()).isEqualTo(PaymentStatus.FAILED);
        assertThat(updatedIntent.getGatewayTransactionId()).isEqualTo(chargeId);

        OrderEntity updatedOrder = orderRepository.findById(new OrderId(orderId)).orElseThrow();
        assertThat(updatedOrder.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(updatedOrder.getReservedUntil()).isNull();

        ProductVariantEntity restored = variantRepository.findById(variant.getId()).orElseThrow();
        assertThat(restored.getStockQuantity()).isEqualTo(initialStock);
        assertThat(restored.getReservedQuantity()).isEqualTo(0);
        assertThat(restored.getAvailableStock()).isEqualTo(initialStock);

        List<InventoryMovementEntity> releases =
                movementRepository.findByOrderIdAndType(orderId, InventoryMovementType.RELEASE);
        assertThat(releases).hasSize(1);
        assertThat(releases.get(0).getDelta()).isEqualTo(qty);
        assertThat(releases.get(0).getReason()).isEqualTo("PAYMENT_" + failureStatus);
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
