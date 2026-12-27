package com.ruml.ecommerce.presentation.controller.main;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ruml.ecommerce.core.perfume.dao.jpa.PerfumeRepository;
import com.ruml.ecommerce.core.perfume.entity.PerfumeEntity;
import com.ruml.ecommerce.core.perfume.entity.readmodel.PerfumeReadModel;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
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
@Testcontainers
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
                .andExpect(jsonPath("$.store.currency").value("JOD"));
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
