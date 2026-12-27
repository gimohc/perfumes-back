package com.ruml.ecommerce.presentation.spring.filter;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class CorrelationIdFilterTest {

    private final CorrelationIdFilter filter = new CorrelationIdFilter();

    @Test
    void preservesValidCorrelationIdAndCleansMdc() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/perfumes");
        request.addHeader("X-Correlation-ID", "req-abc-123-XYZ");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<String> seenInMdc = new AtomicReference<>();

        filter.doFilter(request, response, (req, res) -> seenInMdc.set(MDC.get("correlationId")));

        assertEquals("req-abc-123-XYZ", seenInMdc.get());
        assertEquals("req-abc-123-XYZ", response.getHeader("X-Correlation-ID"));
        assertNull(MDC.get("correlationId"));
    }

    @Test
    void replacesMaliciousOrInvalidCorrelationIdsWithUuid() throws Exception {
        String[] invalidValues = {
                "abc\r\nSet-Cookie: evil=1",
                "log\ninjection",
                "bad id with spaces",
                "a".repeat(65),
                "   ",
                "<script>alert(1)</script>"
        };

        for (String invalid : invalidValues) {
            MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/perfumes");
            request.addHeader("X-Correlation-ID", invalid);
            MockHttpServletResponse response = new MockHttpServletResponse();
            AtomicReference<String> seenInMdc = new AtomicReference<>();

            filter.doFilter(request, response, (req, res) -> seenInMdc.set(MDC.get("correlationId")));

            String headerValue = response.getHeader("X-Correlation-ID");
            assertNotEquals(invalid, headerValue);
            assertEquals(headerValue, seenInMdc.get());
            assertDoesNotThrow(() -> UUID.fromString(headerValue));
            assertNull(MDC.get("correlationId"));
        }
    }
}
