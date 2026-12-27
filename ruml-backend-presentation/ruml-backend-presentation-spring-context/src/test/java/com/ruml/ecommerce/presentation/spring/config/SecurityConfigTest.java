package com.ruml.ecommerce.presentation.spring.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContext;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContextHolder;
import com.ruml.ecommerce.presentation.security.filter.jwt.JwtAuthenticationFilter;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = SecurityConfigTest.TestApp.class)
@AutoConfigureMockMvc
@TestPropertySource(properties = {
    "security.jwt.secret=" + SecurityConfigTest.JWT_SECRET,
    "security.jwt.issuer=" + SecurityConfigTest.ISSUER,
    "CORS_ALLOWED_ORIGINS=https://shop.rumlparfum.jo",
    "security.cookie.secure=true"
})
class SecurityConfigTest {

    static final String JWT_SECRET = "test-signing-key-with-more-than-32-utf8-bytes-012345";
    static final String ISSUER = "ruml-api";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private FilterRegistrationBean<JwtAuthenticationFilter> jwtAuthenticationFilterRegistration;

    @Test
    void jwtFilterServletAutoRegistrationIsDisabled() {
        assertFalse(jwtAuthenticationFilterRegistration.isEnabled());
    }

    @Test
    void adminAuditLogsReturns401ProblemJsonWhenUnauthenticated() throws Exception {
        mockMvc.perform(get("/api/admin/audit-logs"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.title").value("Unauthorized"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("Strict-Transport-Security", containsString("max-age=31536000")))
                .andExpect(header().string("Referrer-Policy", "strict-origin-when-cross-origin"));
    }

    @Test
    void adminAuditLogsReturns403ProblemJsonForCustomer() throws Exception {
        String token = signToken("cust-1", "CUSTOMER");

        mockMvc.perform(get("/api/admin/audit-logs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.title").value("Forbidden"));
    }

    @Test
    void adminAuditLogsSucceedsForAdminAndPopulatesRequesterContext() throws Exception {
        String token = signToken("admin-1", "ADMIN");

        mockMvc.perform(get("/api/admin/audit-logs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value("admin-1"))
                .andExpect(jsonPath("$.roles", hasItem("ROLE_ADMIN")));
    }

    @Test
    void adminAuditLogsSucceedsForSuperAdmin() throws Exception {
        String token = signToken("super-1", "SUPER_ADMIN");

        mockMvc.perform(get("/api/admin/audit-logs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value("super-1"))
                .andExpect(jsonPath("$.roles", hasItem("ROLE_SUPER_ADMIN")));
    }

    @Test
    void methodSecurityIsEnabled() throws Exception {
        String customerToken = signToken("cust-2", "CUSTOMER");
        String adminToken = signToken("admin-2", "ADMIN");

        mockMvc.perform(get("/api/custom/method-secured")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/custom/method-secured")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk());
    }

    @Test
    void publicAndRoleBasedEndpointsEnforceMatrix() throws Exception {
        String customerToken = signToken("cust-3", "CUSTOMER");
        String adminToken = signToken("admin-3", "ADMIN");

        mockMvc.perform(get("/api/perfumes")).andExpect(status().isOk());
        mockMvc.perform(post("/api/orders")).andExpect(status().isOk());
        mockMvc.perform(post("/api/auths/login")).andExpect(status().isOk());
        mockMvc.perform(post("/api/auth/login")).andExpect(status().isOk());

        mockMvc.perform(get("/api/auths/session")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/auths/session")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value("cust-3"))
                .andExpect(jsonPath("$.roles", hasItem("ROLE_CUSTOMER")));

        mockMvc.perform(post("/api/perfumes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/perfumes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/orders/admin")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/orders/admin")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/b2b/invoices")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/b2b/invoices")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk());
    }

    @Test
    void corsAllowsConfiguredOriginAndPatchAndBlocksUnknownOrigin() throws Exception {
        mockMvc.perform(options("/api/perfumes")
                        .header(HttpHeaders.ORIGIN, "https://shop.rumlparfum.jo")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "PATCH"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "https://shop.rumlparfum.jo"))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS, "true"))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS, containsString("PATCH")));

        mockMvc.perform(options("/api/perfumes")
                        .header(HttpHeaders.ORIGIN, "https://evil.example")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET"))
                .andExpect(status().isForbidden());
    }

    @Test
    void csrfEnforcedForCookieAuthenticatedStateChangingRequests() throws Exception {
        String adminToken = signToken("admin-4", "ADMIN");
        Cookie authCookie = new Cookie(JwtAuthenticationFilter.AUTH_COOKIE_NAME, adminToken);

        mockMvc.perform(post("/api/perfumes").cookie(authCookie))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/perfumes")
                        .cookie(authCookie)
                        .cookie(new Cookie("XSRF-TOKEN", "csrf-123"))
                        .header("X-XSRF-TOKEN", "csrf-123"))
                .andExpect(status().isOk());
    }

    private String signToken(String subject, String role) {
        Instant now = Instant.now();
        return Jwts.builder()
                .setSubject(subject)
                .setIssuer(ISSUER)
                .setId(UUID.randomUUID().toString())
                .claim("role", role)
                .setIssuedAt(Date.from(now))
                .setExpiration(Date.from(now.plusSeconds(900)))
                .signWith(Keys.hmacShaKeyFor(JWT_SECRET.getBytes(StandardCharsets.UTF_8)), SignatureAlgorithm.HS256)
                .compact();
    }

    @SpringBootConfiguration
    @EnableAutoConfiguration
    @Import({SecurityConfig.class, FilterConfig.class, I18nWebMvcConfigurer.class, JwtAuthenticationFilter.class, StubController.class})
    static class TestApp {
        @Bean
        ObjectMapper objectMapper() {
            return new ObjectMapper();
        }
    }

    @RestController
    static class StubController {
        @GetMapping("/api/admin/audit-logs")
        Map<String, Object> auditLogs() {
            return contextMap();
        }

        @GetMapping("/api/auths/session")
        Map<String, Object> session() {
            return contextMap();
        }

        @PostMapping("/api/auths/login")
        String loginAlias() {
            return "ok";
        }

        @PostMapping("/api/auth/login")
        String login() {
            return "ok";
        }

        @GetMapping("/api/perfumes")
        String getPerfumes() {
            return "ok";
        }

        @PostMapping("/api/perfumes")
        String createPerfume() {
            return "ok";
        }

        @PostMapping("/api/orders")
        String createOrder() {
            return "ok";
        }

        @GetMapping("/api/orders/admin")
        String listOrdersAdmin() {
            return "ok";
        }

        @GetMapping("/api/b2b/invoices")
        String listInvoices() {
            return "ok";
        }

        @GetMapping("/api/custom/method-secured")
        @PreAuthorize("hasRole('ADMIN')")
        String methodSecured() {
            return "ok";
        }

        private Map<String, Object> contextMap() {
            RequesterContext ctx = RequesterContextHolder.getContext();
            return Map.of(
                    "userId", ctx != null && ctx.userId() != null ? ctx.userId() : "",
                    "roles", ctx != null ? ctx.roles() : java.util.Set.of());
        }
    }
}
