package com.ruml.ecommerce.presentation.security.filter.jwt;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class JwtAuthenticationFilterTest {

    private static final String VALID_SECRET = "test-signing-key-with-more-than-32-utf8-bytes-012345";
    private static final String ISSUER = "ruml-api";

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void constructorRejectsMissingOrShortSecret() {
        assertThrows(IllegalStateException.class, () -> new JwtAuthenticationFilter(null, ISSUER));
        assertThrows(IllegalStateException.class, () -> new JwtAuthenticationFilter("", ISSUER));
        assertThrows(IllegalStateException.class, () -> new JwtAuthenticationFilter("short-secret", ISSUER));
    }

    @Test
    void authenticatesValidTokenWithRoleAndIssuer() throws Exception {
        JwtAuthenticationFilter filter = new JwtAuthenticationFilter(VALID_SECRET, ISSUER);
        String token = signToken("user-1", "ADMIN", ISSUER, VALID_SECRET);

        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpServletResponse response = mock(HttpServletResponse.class);
        FilterChain chain = mock(FilterChain.class);
        when(request.getCookies()).thenReturn(null);
        when(request.getHeader("Authorization")).thenReturn("Bearer " + token);

        filter.doFilterInternal(request, response, chain);

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        assertNotNull(auth);
        assertEquals("user-1", auth.getPrincipal());
        assertTrue(auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority())));
        verify(chain).doFilter(request, response);
    }

    @Test
    void rejectsTokenWithWrongIssuerOrSecret() throws Exception {
        JwtAuthenticationFilter filter = new JwtAuthenticationFilter(VALID_SECRET, ISSUER);
        String wrongIssuerToken = signToken("user-1", "ADMIN", "other-issuer", VALID_SECRET);

        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpServletResponse response = mock(HttpServletResponse.class);
        FilterChain chain = mock(FilterChain.class);
        when(request.getCookies()).thenReturn(null);
        when(request.getHeader("Authorization")).thenReturn("Bearer " + wrongIssuerToken);

        filter.doFilterInternal(request, response, chain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verify(chain).doFilter(request, response);
    }

    @Test
    void rejectsExpiredTokenAndClearsContext() throws Exception {
        JwtAuthenticationFilter filter = new JwtAuthenticationFilter(VALID_SECRET, ISSUER);
        Instant past = Instant.now().minusSeconds(3600);
        String expiredToken = Jwts.builder()
                .setSubject("user-1")
                .setIssuer(ISSUER)
                .setId(UUID.randomUUID().toString())
                .claim("role", "ADMIN")
                .setIssuedAt(Date.from(past.minusSeconds(60)))
                .setExpiration(Date.from(past))
                .signWith(Keys.hmacShaKeyFor(VALID_SECRET.getBytes(StandardCharsets.UTF_8)), SignatureAlgorithm.HS256)
                .compact();

        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpServletResponse response = mock(HttpServletResponse.class);
        FilterChain chain = mock(FilterChain.class);
        when(request.getCookies()).thenReturn(null);
        when(request.getHeader("Authorization")).thenReturn("Bearer " + expiredToken);

        filter.doFilterInternal(request, response, chain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verify(chain).doFilter(request, response);
    }

    @Test
    void fallsBackToBearerHeaderWhenAuthCookieIsBlank() throws Exception {
        JwtAuthenticationFilter filter = new JwtAuthenticationFilter(VALID_SECRET, ISSUER);
        String token = signToken("user-2", "CUSTOMER", ISSUER, VALID_SECRET);

        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpServletResponse response = mock(HttpServletResponse.class);
        FilterChain chain = mock(FilterChain.class);
        when(request.getCookies()).thenReturn(
                new jakarta.servlet.http.Cookie[] { new jakarta.servlet.http.Cookie("ruml_auth_token", "   ") });
        when(request.getHeader("Authorization")).thenReturn("Bearer " + token);

        filter.doFilterInternal(request, response, chain);

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        assertNotNull(auth);
        assertEquals("user-2", auth.getPrincipal());
        assertTrue(auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_CUSTOMER".equals(a.getAuthority())));
        verify(chain).doFilter(request, response);
    }

    @Test
    void authenticatesFromAuthCookie() throws Exception {
        JwtAuthenticationFilter filter = new JwtAuthenticationFilter(VALID_SECRET, ISSUER);
        String token = signToken("cookie-user", "SUPER_ADMIN", ISSUER, VALID_SECRET);

        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpServletResponse response = mock(HttpServletResponse.class);
        FilterChain chain = mock(FilterChain.class);
        when(request.getCookies()).thenReturn(
                new jakarta.servlet.http.Cookie[] { new jakarta.servlet.http.Cookie("ruml_auth_token", token) });

        filter.doFilterInternal(request, response, chain);

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        assertNotNull(auth);
        assertEquals("cookie-user", auth.getPrincipal());
        assertTrue(auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_SUPER_ADMIN".equals(a.getAuthority())));
        verify(chain).doFilter(request, response);
    }

    private String signToken(String subject, String role, String issuer, String secret) {
        Instant now = Instant.now();
        return Jwts.builder()
                .setSubject(subject)
                .setIssuer(issuer)
                .setId(UUID.randomUUID().toString())
                .claim("role", role)
                .setIssuedAt(Date.from(now))
                .setExpiration(Date.from(now.plusSeconds(900)))
                .signWith(Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8)), SignatureAlgorithm.HS256)
                .compact();
    }
}
