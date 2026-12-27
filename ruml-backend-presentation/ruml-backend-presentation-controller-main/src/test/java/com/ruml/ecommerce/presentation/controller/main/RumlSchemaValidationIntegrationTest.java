package com.ruml.ecommerce.presentation.controller.main;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ruml.ecommerce.core.perfume.dao.jpa.PerfumeRepository;
import com.ruml.ecommerce.core.perfume.entity.PerfumeEntity;
import com.ruml.ecommerce.core.perfume.entity.readmodel.PerfumeReadModel;
import jakarta.servlet.http.Cookie;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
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
class RumlSchemaValidationIntegrationTest {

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
    private PerfumeRepository perfumeRepository;

    @Test
    void storeSettingsReturnsSeededStore() throws Exception {
        mockMvc.perform(get("/api/settings/store"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.store.storeId").value("store-uuid-0001"))
                .andExpect(jsonPath("$.store.currency").value("JOD"))
                .andExpect(jsonPath("$.store.addressEn").value("Abdoun, Amman, Jordan"))
                .andExpect(jsonPath("$.store.addressAr").value("عبدون، عمّان، الأردن"))
                .andExpect(jsonPath("$.store.cliqAlias").value("RUMLJO"))
                .andExpect(jsonPath("$.store.carFreshenerMoq").value(10))
                .andExpect(jsonPath("$.store.b2bMoq").value(50));
    }

    @Test
    void catalogEndpointsReturnSeededBilingualDtos() throws Exception {
        mockMvc.perform(get("/api/perfumes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].titleEn").isNotEmpty())
                .andExpect(jsonPath("$.content[0].titleAr").isNotEmpty());

        mockMvc.perform(get("/api/perfumes").param("q", "Oud").param("family", "woody"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));

        mockMvc.perform(get("/api/perfumes/families"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.families").isArray());

        mockMvc.perform(get("/api/perfumes/perfume-uuid-0001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.variants").isArray())
                .andExpect(jsonPath("$.variants.length()").value(3))
                .andExpect(jsonPath("$.variants[0].sku").isNotEmpty())
                .andExpect(jsonPath("$.variants[0].volumeMl").isNumber())
                .andExpect(jsonPath("$.variants[0].priceJod").isNumber())
                .andExpect(jsonPath("$.variants[0].availableStock").isNumber())
                .andExpect(jsonPath("$.variants[0].stockStatus").isNotEmpty());

        mockMvc.perform(get("/api/bottles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].titleEn").isNotEmpty())
                .andExpect(jsonPath("$.content[0].titleAr").isNotEmpty());

        mockMvc.perform(get("/api/car-fresheners"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].titleEn").isNotEmpty())
                .andExpect(jsonPath("$.content[0].titleAr").isNotEmpty());

        mockMvc.perform(get("/api/notes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].nameEn").isNotEmpty())
                .andExpect(jsonPath("$.content[0].nameAr").isNotEmpty());

        mockMvc.perform(get("/api/notes").param("category", "top"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());

        mockMvc.perform(get("/api/offers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].titleEn").isNotEmpty())
                .andExpect(jsonPath("$.content[0].titleAr").isNotEmpty());

        mockMvc.perform(get("/api/reviews"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].authorName").isNotEmpty());
    }

    @Test
    void authRegisterLoginSessionFlowWorksEndToEnd() throws Exception {
        mockMvc.perform(get("/api/auth/session"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.authenticated").value(false))
                .andExpect(jsonPath("$.user").doesNotExist());

        String registerPayload = """
                {"email":"e2e-buyer@ruml.jo","password":"StrongPassword123!","name":"Tariq Test","phone":"+962790001122"}
                """;
        MvcResult registerResult = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.email").value("e2e-buyer@ruml.jo"))
                .andExpect(jsonPath("$.user.name").value("Tariq Test"))
                .andExpect(jsonPath("$.user.role").value("CUSTOMER"))
                .andReturn();

        Cookie registerAuthCookie = registerResult.getResponse().getCookie("ruml_auth_token");
        assertThat(registerAuthCookie).isNotNull();

        String loginPayload = """
                {"email":"e2e-buyer@ruml.jo","password":"StrongPassword123!"}
                """;
        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.email").value("e2e-buyer@ruml.jo"))
                .andReturn();

        Cookie loginAuthCookie = loginResult.getResponse().getCookie("ruml_auth_token");
        assertThat(loginAuthCookie).isNotNull();

        mockMvc.perform(get("/api/auth/session").cookie(loginAuthCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.authenticated").value(true))
                .andExpect(jsonPath("$.user.email").value("e2e-buyer@ruml.jo"))
                .andExpect(jsonPath("$.user.role").value("CUSTOMER"));
    }

    @Test
    void openApiDocsContainStandardizedEndpoints() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("\"/api/auth/register\"")))
                .andExpect(content().string(containsString("\"/api/auth/login\"")))
                .andExpect(content().string(containsString("\"/api/auth/session\"")))
                .andExpect(content().string(containsString("\"/api/perfumes/families\"")))
                .andExpect(content().string(containsString("\"/api/bottles\"")))
                .andExpect(content().string(containsString("\"/api/car-fresheners\"")))
                .andExpect(content().string(containsString("\"/api/notes\"")))
                .andExpect(content().string(containsString("\"/api/offers\"")))
                .andExpect(content().string(containsString("\"/api/reviews\"")))
                .andExpect(content().string(containsString("\"/api/cart/merge\"")))
                .andExpect(content().string(containsString("\"/api/account/profile\"")))
                .andExpect(content().string(containsString("\"/api/admin/orders\"")))
                .andExpect(content().string(containsString("\"/api/admin/metrics\"")))
                .andExpect(content().string(containsString("\"/api/admin/messages/{id}/reply\"")));
    }

    @Test
    void perfumeRepositoryReadModelAndCreatedAtSortWorkWithSeededData() {
        Page<PerfumeEntity> page = perfumeRepository.findAll(
                PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "createdAt"))
        );
        assertThat(page.getTotalElements()).isEqualTo(2);

        List<PerfumeReadModel> readModels = perfumeRepository.findAllReadModels();
        assertThat(readModels).hasSize(2);
        assertThat(readModels).extracting(PerfumeReadModel::concentration)
                .containsExactlyInAnyOrder("EAU_DE_PARFUM", "EXTRAIT_DE_PARFUM");
    }
}
