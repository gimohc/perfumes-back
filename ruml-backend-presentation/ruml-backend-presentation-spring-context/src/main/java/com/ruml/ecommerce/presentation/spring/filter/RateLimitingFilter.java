package com.ruml.ecommerce.presentation.spring.filter;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;

public class RateLimitingFilter extends OncePerRequestFilter {

    private static final int AUTH_LIMIT_PER_MINUTE = 5;
    private static final int STANDARD_LIMIT_PER_MINUTE = 10;
    private static final int MAX_TRACKED_KEYS = 50_000;
    private static final int MAX_INSPECTED_BODY_BYTES = 4_096;

    private static final Set<String> AUTH_RATE_LIMITED_PATHS = Set.of(
            "/api/auth/login",
            "/api/auths/login",
            "/api/auth/forgot-password",
            "/api/auths/forgot-password"
    );

    private static final Set<String> STANDARD_RATE_LIMITED_PATHS = Set.of(
            "/api/contact",
            "/api/orders"
    );

    private final ObjectMapper objectMapper;
    private final Map<String, Bucket> buckets = Collections.synchronizedMap(
            new LinkedHashMap<>(256, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, Bucket> eldest) {
                    return size() > MAX_TRACKED_KEYS;
                }
            });

    public RateLimitingFilter() {
        this(new ObjectMapper());
    }

    public RateLimitingFilter(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        if (!"POST".equalsIgnoreCase(request.getMethod())) {
            filterChain.doFilter(request, response);
            return;
        }

        String path = normalizePath(request);
        if (AUTH_RATE_LIMITED_PATHS.contains(path)) {
            handleAuthRateLimit(request, response, filterChain, path);
            return;
        }
        if (STANDARD_RATE_LIMITED_PATHS.contains(path)) {
            String clientIp = resolveClientIp(request);
            ConsumptionProbe probe = consume("std:" + path + ":" + clientIp, STANDARD_LIMIT_PER_MINUTE);
            if (!probe.isConsumed()) {
                writeTooManyRequests(response, path, probe);
                return;
            }
        }

        filterChain.doFilter(request, response);
    }

    private void handleAuthRateLimit(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain,
            String path) throws ServletException, IOException {
        String clientIp = resolveClientIp(request);
        ConsumptionProbe ipProbe = consume("auth:ip:" + path + ":" + clientIp, AUTH_LIMIT_PER_MINUTE);
        if (!ipProbe.isConsumed()) {
            writeTooManyRequests(response, path, ipProbe);
            return;
        }

        HttpServletRequest requestToPass = request;
        if (isJsonContentType(request.getContentType())) {
            byte[] body = readBodyUpToLimit(request.getInputStream(), MAX_INSPECTED_BODY_BYTES);
            String email = extractEmail(body);
            if (body.length <= MAX_INSPECTED_BODY_BYTES) {
                requestToPass = new CachedBodyHttpServletRequest(request, body);
            } else {
                // Body exceeded inspection limit; still let downstream read remaining bytes cleanly.
                requestToPass = new PrefixedBodyHttpServletRequest(request, body);
            }
            if (email != null) {
                ConsumptionProbe emailProbe = consume("auth:email:" + path + ":" + email, AUTH_LIMIT_PER_MINUTE);
                if (!emailProbe.isConsumed()) {
                    writeTooManyRequests(response, path, emailProbe);
                    return;
                }
            }
        }

        filterChain.doFilter(requestToPass, response);
    }

    private ConsumptionProbe consume(String key, int limitPerMinute) {
        Bucket bucket;
        synchronized (buckets) {
            bucket = buckets.computeIfAbsent(key, k -> createBucket(limitPerMinute));
        }
        return bucket.tryConsumeAndReturnRemaining(1);
    }

    private Bucket createBucket(int limitPerMinute) {
        Bandwidth limit = Bandwidth.builder()
                .capacity(limitPerMinute)
                .refillIntervally(limitPerMinute, Duration.ofMinutes(1))
                .build();
        return Bucket.builder().addLimit(limit).build();
    }

    private void writeTooManyRequests(
            HttpServletResponse response,
            String path,
            ConsumptionProbe probe) throws IOException {
        long retryAfterSeconds = Math.max(1L, (long) Math.ceil(probe.getNanosToWaitForRefill() / 1_000_000_000.0));
        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(retryAfterSeconds));
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("type", "https://api.rumlscents.com/errors/too-many-requests");
        body.put("title", "Too Many Requests");
        body.put("status", HttpStatus.TOO_MANY_REQUESTS.value());
        body.put("detail", "Rate limit exceeded. Please retry later.");
        body.put("instance", path);
        objectMapper.writeValue(response.getOutputStream(), body);
    }

    private String normalizePath(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String contextPath = request.getContextPath();
        if (contextPath != null && !contextPath.isEmpty() && uri.startsWith(contextPath)) {
            uri = uri.substring(contextPath.length());
        }
        if (uri.length() > 1 && uri.endsWith("/")) {
            uri = uri.substring(0, uri.length() - 1);
        }
        return uri;
    }

    private String resolveClientIp(HttpServletRequest request) {
        String remoteAddr = request.getRemoteAddr();
        return (remoteAddr != null && !remoteAddr.isBlank()) ? remoteAddr.trim() : "unknown";
    }

    private boolean isJsonContentType(String contentType) {
        return contentType != null && contentType.toLowerCase(Locale.ROOT).contains("application/json");
    }

    private byte[] readBodyUpToLimit(InputStream in, int maxBytes) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        byte[] chunk = new byte[512];
        int total = 0;
        int read;
        while (total <= maxBytes && (read = in.read(chunk, 0, Math.min(chunk.length, (maxBytes + 1) - total))) != -1) {
            buffer.write(chunk, 0, read);
            total += read;
        }
        return buffer.toByteArray();
    }

    private String extractEmail(byte[] body) {
        if (body == null || body.length == 0 || body.length > MAX_INSPECTED_BODY_BYTES) {
            return null;
        }
        try {
            JsonNode root = objectMapper.readTree(body);
            if (root == null || !root.isObject()) {
                return null;
            }
            JsonNode emailNode = root.get("email");
            if (emailNode == null || emailNode.isNull() || emailNode.isContainerNode()) {
                return null;
            }
            String email = emailNode.asText().trim().toLowerCase(Locale.ROOT);
            return email.isEmpty() ? null : email;
        } catch (IOException ignored) {
            return null;
        }
    }

    private static final class CachedBodyHttpServletRequest extends HttpServletRequestWrapper {
        private final byte[] body;

        CachedBodyHttpServletRequest(HttpServletRequest request, byte[] body) {
            super(request);
            this.body = body;
        }

        @Override
        public ServletInputStream getInputStream() {
            ByteArrayInputStream stream = new ByteArrayInputStream(body);
            return new ServletInputStream() {
                @Override
                public boolean isFinished() {
                    return stream.available() == 0;
                }

                @Override
                public boolean isReady() {
                    return true;
                }

                @Override
                public void setReadListener(ReadListener listener) {
                    // Synchronous wrapper
                }

                @Override
                public int read() {
                    return stream.read();
                }
            };
        }

        @Override
        public BufferedReader getReader() {
            return new BufferedReader(new InputStreamReader(getInputStream(), StandardCharsets.UTF_8));
        }
    }

    private static final class PrefixedBodyHttpServletRequest extends HttpServletRequestWrapper {
        private final byte[] prefix;
        private final InputStream delegate;

        PrefixedBodyHttpServletRequest(HttpServletRequest request, byte[] prefix) throws IOException {
            super(request);
            this.prefix = prefix;
            this.delegate = request.getInputStream();
        }

        @Override
        public ServletInputStream getInputStream() {
            ByteArrayInputStream prefixStream = new ByteArrayInputStream(prefix);
            return new ServletInputStream() {
                @Override
                public boolean isFinished() {
                    return false;
                }

                @Override
                public boolean isReady() {
                    return true;
                }

                @Override
                public void setReadListener(ReadListener listener) {
                    // Synchronous wrapper
                }

                @Override
                public int read() throws IOException {
                    int b = prefixStream.read();
                    return (b != -1) ? b : delegate.read();
                }
            };
        }

        @Override
        public BufferedReader getReader() {
            return new BufferedReader(new InputStreamReader(getInputStream(), StandardCharsets.UTF_8));
        }
    }
}
