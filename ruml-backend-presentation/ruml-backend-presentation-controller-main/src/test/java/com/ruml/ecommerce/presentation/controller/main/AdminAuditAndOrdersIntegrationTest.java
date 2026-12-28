package com.ruml.ecommerce.presentation.controller.main;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ruml.ecommerce.core.audit.dao.jpa.AuditRepository;
import com.ruml.ecommerce.core.audit.entity.AuditEntity;
import com.ruml.ecommerce.core.audit.factory.request.LogAuditActionRequest;
import com.ruml.ecommerce.core.audit.identity.AuditId;
import com.ruml.ecommerce.core.audit.usecase.LogAuditActionUseCase;
import com.ruml.ecommerce.core.auth.function.TokenGenerator;
import com.ruml.ecommerce.core.order.dao.jpa.OrderRepository;
import com.ruml.ecommerce.core.order.entity.OrderEntity;
import com.ruml.ecommerce.core.order.entity.OrderItem;
import com.ruml.ecommerce.core.order.identity.OrderId;
import jakarta.servlet.http.Cookie;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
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
class AdminAuditAndOrdersIntegrationTest {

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
    private TokenGenerator tokenGenerator;

    @Autowired
    private LogAuditActionUseCase logAuditActionUseCase;

    @Autowired
    private AuditRepository auditRepository;

    @Autowired
    private OrderRepository orderRepository;

    private Cookie adminCookie() {
        return new Cookie("ruml_auth_token", tokenGenerator.generateToken("admin-uuid-0001", "ADMIN"));
    }

    @Test
    void auditLogPersistsAndAppearsInAdminAuditLogsEndpoint() throws Exception {
        long beforeCount = auditRepository.count();

        var created = logAuditActionUseCase.execute(new LogAuditActionRequest(
                "admin-uuid-0001",
                "admin@rumlparfum.jo",
                "TEST_CREATE",
                "promo_code",
                "promo-1",
                null,
                "{\"code\":\"TEST10\"}",
                "127.0.0.1"));

        assertThat(created.id()).isNotBlank();
        assertThat(auditRepository.count()).isEqualTo(beforeCount + 1);
        AuditEntity reloaded = auditRepository.findById(new AuditId(created.id())).orElseThrow();
        assertThat(reloaded.getAction()).isEqualTo("TEST_CREATE");
        assertThat(reloaded.getAdminEmail()).isEqualTo("admin@rumlparfum.jo");

        mockMvc.perform(get("/api/admin/audit-logs").cookie(adminCookie()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.content[0].action").value("TEST_CREATE"));
    }

    @Test
    void auditedAdminMutationPersistsAuditLogViaAspect() throws Exception {
        String orderId = "ord-audit-" + UUID.randomUUID().toString().substring(0, 8);
        OrderItem item = new OrderItem("perfume-uuid-0001", 1, new BigDecimal("50.00"));
        OrderEntity order = new OrderEntity(
                new OrderId(orderId),
                null,
                List.of(item),
                "JOD",
                BigDecimal.ZERO,
                new BigDecimal("5.00"),
                new BigDecimal("0.16"),
                false,
                "JO",
                "Amman",
                "Amman",
                "Abdoun",
                "Test Guest",
                "guest@ruml.jo",
                "+962790000000");
        orderRepository.saveAndFlush(order);

        long beforeCount = auditRepository.count();

        String csrfToken = UUID.randomUUID().toString();
        mockMvc.perform(patch("/api/admin/orders/" + orderId + "/status")
                        .cookie(adminCookie(), new Cookie("XSRF-TOKEN", csrfToken))
                        .header("X-XSRF-TOKEN", csrfToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"CANCELLED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        assertThat(auditRepository.count()).isEqualTo(beforeCount + 1);
        List<AuditEntity> logs = auditRepository.findAll();
        assertThat(logs).anySatisfy(entry -> {
            assertThat(entry.getAction()).isEqualTo("ORDER_STATUS_UPDATE");
            assertThat(entry.getResource()).isEqualTo("order");
            assertThat(entry.getResourceId()).isEqualTo(orderId);
            assertThat(entry.getAdminId()).isEqualTo("admin-uuid-0001");
            assertThat(entry.getAdminEmail()).isEqualTo("admin@rumlparfum.jo");
            assertThat(entry.getBeforeState()).contains("PENDING_PAYMENT");
            assertThat(entry.getAfterState()).contains("CANCELLED");
        });
    }

    @Test
    void adminOrdersEndpointHandlesAllNullAndPresentFilterCombinationsOnPostgres() throws Exception {
        String orderId = "ord-filter-" + UUID.randomUUID().toString().substring(0, 8);
        OrderItem item = new OrderItem("perfume-uuid-0001", 1, new BigDecimal("100.00"));
        OrderEntity order = new OrderEntity(
                new OrderId(orderId),
                null,
                List.of(item),
                "JOD",
                BigDecimal.ZERO,
                new BigDecimal("5.00"),
                new BigDecimal("0.16"),
                false,
                "JO",
                "Amman",
                "Amman",
                "Abdoun",
                "Test Guest",
                "guest@ruml.jo",
                "+962790000000");
        orderRepository.saveAndFlush(order);

        String today = LocalDate.now(ZoneOffset.UTC).toString();
        String yesterday = LocalDate.now(ZoneOffset.UTC).minusDays(1).toString();
        String tomorrow = LocalDate.now(ZoneOffset.UTC).plusDays(1).toString();

        // All optional filters null (exact live E2E bug trigger)
        mockMvc.perform(get("/api/admin/orders").cookie(adminCookie()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.totalElements").isNumber());

        // Search only
        mockMvc.perform(get("/api/admin/orders").cookie(adminCookie()).param("search", orderId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].orderId").value(orderId));

        // Status only
        mockMvc.perform(get("/api/admin/orders").cookie(adminCookie()).param("status", "PENDING_PAYMENT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.orderId == '" + orderId + "')]").exists());

        // Amount range only
        mockMvc.perform(get("/api/admin/orders").cookie(adminCookie())
                        .param("minAmount", "50.00")
                        .param("maxAmount", "500.00"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.orderId == '" + orderId + "')]").exists());

        // Date range only
        mockMvc.perform(get("/api/admin/orders").cookie(adminCookie())
                        .param("startDate", today)
                        .param("endDate", today))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.orderId == '" + orderId + "')]").exists());

        // Out-of-range date returns empty
        mockMvc.perform(get("/api/admin/orders").cookie(adminCookie())
                        .param("startDate", yesterday)
                        .param("endDate", yesterday))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.orderId == '" + orderId + "')]").doesNotExist());

        // Only startDate
        mockMvc.perform(get("/api/admin/orders").cookie(adminCookie()).param("startDate", today))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.orderId == '" + orderId + "')]").exists());

        // Only endDate
        mockMvc.perform(get("/api/admin/orders").cookie(adminCookie()).param("endDate", tomorrow))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.orderId == '" + orderId + "')]").exists());

        // All filters combined
        mockMvc.perform(get("/api/admin/orders").cookie(adminCookie())
                        .param("status", "PENDING_PAYMENT")
                        .param("search", orderId.substring(0, 10))
                        .param("minAmount", "10.00")
                        .param("maxAmount", "1000.00")
                        .param("startDate", today)
                        .param("endDate", tomorrow))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].orderId").value(orderId));
    }
}
