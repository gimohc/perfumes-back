package com.ruml.ecommerce.presentation.controller.main;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ruml.ecommerce.presentation.controller.audit.AuditController;
import com.ruml.ecommerce.presentation.controller.auth.AuthController;
import com.ruml.ecommerce.presentation.controller.b2b.B2bController;
import com.ruml.ecommerce.presentation.controller.order.OrderController;
import com.ruml.ecommerce.presentation.controller.payment.PaymentWebhookController;
import com.ruml.ecommerce.presentation.controller.perfume.PerfumeController;
import com.ruml.ecommerce.presentation.controller.store.StoreController;
import com.ruml.ecommerce.presentation.controller.storefront.AccountController;
import com.ruml.ecommerce.presentation.controller.storefront.AdminController;
import com.ruml.ecommerce.presentation.controller.storefront.AdminInventoryController;
import com.ruml.ecommerce.presentation.controller.storefront.BottleController;
import com.ruml.ecommerce.presentation.controller.storefront.CarFreshenerController;
import com.ruml.ecommerce.presentation.controller.storefront.CartController;
import com.ruml.ecommerce.presentation.controller.storefront.NoteController;
import com.ruml.ecommerce.presentation.controller.storefront.OfferController;
import com.ruml.ecommerce.presentation.controller.storefront.ReviewController;
import com.ruml.ecommerce.presentation.controller.support.SupportController;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.MOCK,
        properties = {
                "spring.datasource.url=jdbc:postgresql://localhost:5432/ruml_db",
                "spring.datasource.username=postgres",
                "spring.datasource.password=postgres",
                "spring.jpa.hibernate.ddl-auto=none",
                "spring.liquibase.enabled=false",
                "security.jwt.secret=test-jwt-secret-key-at-least-32-bytes-long",
                "payments.tap.webhook-secret=test-tap-webhook-secret"
        }
)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RumlApplicationContextTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping handlerMapping;

    @Test
    void contextLoadsAndRegistersAllControllers() {
        Set<Class<?>> registeredControllers = handlerMapping.getHandlerMethods().values().stream()
                .map(HandlerMethod::getBeanType)
                .collect(Collectors.toSet());

        assertThat(registeredControllers).contains(
                AuthController.class,
                StoreController.class,
                PerfumeController.class,
                OrderController.class,
                SupportController.class,
                AuditController.class,
                B2bController.class,
                PaymentWebhookController.class,
                BottleController.class,
                CarFreshenerController.class,
                NoteController.class,
                OfferController.class,
                ReviewController.class,
                CartController.class,
                AccountController.class,
                AdminController.class,
                AdminInventoryController.class
        );
    }

    @Test
    void actuatorHealthReturnsUp() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }
}
