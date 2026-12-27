package com.ruml.ecommerce.presentation.spring.filter;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RateLimitingFilterTest {

    @Test
    void loginEndpointLimitsToFiveRequestsPerMinutePerIpAndPreservesBody() throws Exception {
        RateLimitingFilter filter = new RateLimitingFilter();
        String payload = "{\"email\":\"user@ruml.jo\",\"password\":\"secret\"}";

        for (int i = 0; i < 5; i++) {
            MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/auth/login");
            request.setRemoteAddr("203.0.113.10");
            request.setContentType(MediaType.APPLICATION_JSON_VALUE);
            request.setContent(payload.getBytes(StandardCharsets.UTF_8));
            MockHttpServletResponse response = new MockHttpServletResponse();
            AtomicReference<String> downstreamBody = new AtomicReference<>();

            filter.doFilter(request, response, (req, res) -> {
                downstreamBody.set(new String(req.getInputStream().readAllBytes(), StandardCharsets.UTF_8));
            });

            assertEquals(200, response.getStatus());
            assertEquals(payload, downstreamBody.get());
        }

        MockHttpServletRequest sixth = new MockHttpServletRequest("POST", "/api/auth/login");
        sixth.setRemoteAddr("203.0.113.10");
        sixth.setContentType(MediaType.APPLICATION_JSON_VALUE);
        sixth.setContent(payload.getBytes(StandardCharsets.UTF_8));
        MockHttpServletResponse sixthResponse = new MockHttpServletResponse();

        filter.doFilter(sixth, sixthResponse, (req, res) -> res.getWriter().write("should not run"));

        assertEquals(429, sixthResponse.getStatus());
        assertNotNull(sixthResponse.getHeader(HttpHeaders.RETRY_AFTER));
        assertTrue(Long.parseLong(sixthResponse.getHeader(HttpHeaders.RETRY_AFTER)) >= 1L);
        assertTrue(sixthResponse.getContentAsString().contains("Too Many Requests"));
    }

    @Test
    void loginAliasAndEmailBucketAreRateLimitedAcrossIps() throws Exception {
        RateLimitingFilter filter = new RateLimitingFilter();
        String payload = "{\"email\":\"Target@Ruml.jo\",\"password\":\"wrong\"}";

        for (int i = 0; i < 5; i++) {
            MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/auths/login");
            request.setRemoteAddr("198.51.100." + (i + 1));
            request.setContentType(MediaType.APPLICATION_JSON_VALUE);
            request.setContent(payload.getBytes(StandardCharsets.UTF_8));
            MockHttpServletResponse response = new MockHttpServletResponse();

            filter.doFilter(request, response, (req, res) -> {});
            assertEquals(200, response.getStatus());
        }

        MockHttpServletRequest sixth = new MockHttpServletRequest("POST", "/api/auths/login");
        sixth.setRemoteAddr("198.51.100.99");
        sixth.setContentType(MediaType.APPLICATION_JSON_VALUE);
        sixth.setContent("{\"email\":\"target@ruml.jo\",\"password\":\"wrong\"}".getBytes(StandardCharsets.UTF_8));
        MockHttpServletResponse sixthResponse = new MockHttpServletResponse();

        filter.doFilter(sixth, sixthResponse, (req, res) -> {});
        assertEquals(429, sixthResponse.getStatus());
        assertNotNull(sixthResponse.getHeader(HttpHeaders.RETRY_AFTER));
    }

    @Test
    void contactAndOrdersEndpointsAllowTenAndBlockEleventh() throws Exception {
        RateLimitingFilter filter = new RateLimitingFilter();

        for (String path : new String[] {"/api/contact", "/api/orders"}) {
            for (int i = 0; i < 10; i++) {
                MockHttpServletRequest req = new MockHttpServletRequest("POST", path);
                req.setRemoteAddr("192.0.2.5");
                MockHttpServletResponse res = new MockHttpServletResponse();
                filter.doFilter(req, res, (r, s) -> {});
                assertEquals(200, res.getStatus());
            }

            MockHttpServletRequest eleventh = new MockHttpServletRequest("POST", path);
            eleventh.setRemoteAddr("192.0.2.5");
            MockHttpServletResponse res = new MockHttpServletResponse();
            filter.doFilter(eleventh, res, (r, s) -> {});
            assertEquals(429, res.getStatus());
            assertNotNull(res.getHeader(HttpHeaders.RETRY_AFTER));
        }
    }

    @Test
    void getRequestsBypassRateLimiting() throws Exception {
        RateLimitingFilter filter = new RateLimitingFilter();

        for (int i = 0; i < 15; i++) {
            MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/orders");
            req.setRemoteAddr("192.0.2.8");
            MockHttpServletResponse res = new MockHttpServletResponse();
            filter.doFilter(req, res, (r, s) -> {});
            assertEquals(200, res.getStatus());
        }
    }
}
