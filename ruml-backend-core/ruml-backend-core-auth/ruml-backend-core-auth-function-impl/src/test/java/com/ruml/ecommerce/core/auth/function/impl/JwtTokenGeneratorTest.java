package com.ruml.ecommerce.core.auth.function.impl;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import io.jsonwebtoken.security.SignatureException;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtTokenGeneratorTest {

    private static final String VALID_SECRET = "test-signing-key-with-more-than-32-utf8-bytes-012345";
    private static final long FIFTEEN_MINUTES_MS = 900_000L;
    private static final String ISSUER = "ruml-api";

    @Test
    void constructorRejectsNullSecret() {
        assertThrows(IllegalStateException.class,
                () -> new JwtTokenGenerator(null, FIFTEEN_MINUTES_MS, ISSUER));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "too-short", "31-bytes-secret-value-123456789"})
    void constructorRejectsBlankOrShortSecret(String secret) {
        assertThrows(IllegalStateException.class,
                () -> new JwtTokenGenerator(secret, FIFTEEN_MINUTES_MS, ISSUER));
    }

    @Test
    void constructorRejectsNonPositiveExpiration() {
        assertThrows(IllegalStateException.class,
                () -> new JwtTokenGenerator(VALID_SECRET, 0L, ISSUER));
        assertThrows(IllegalStateException.class,
                () -> new JwtTokenGenerator(VALID_SECRET, -1000L, ISSUER));
    }

    @Test
    void constructorRejectsBlankIssuer() {
        assertThrows(IllegalStateException.class,
                () -> new JwtTokenGenerator(VALID_SECRET, FIFTEEN_MINUTES_MS, "   "));
    }

    @Test
    void generatesAccessTokenWithRequiredClaimsAnd15MinuteExpiry() {
        JwtTokenGenerator generator = new JwtTokenGenerator(VALID_SECRET, FIFTEEN_MINUTES_MS, ISSUER);

        String token = generator.generateToken("user-123", "ADMIN");

        Claims claims = Jwts.parserBuilder()
                .setSigningKey(Keys.hmacShaKeyFor(VALID_SECRET.getBytes(StandardCharsets.UTF_8)))
                .requireIssuer(ISSUER)
                .build()
                .parseClaimsJws(token)
                .getBody();

        assertEquals("user-123", claims.getSubject());
        assertEquals("ADMIN", claims.get("role", String.class));
        assertEquals(ISSUER, claims.getIssuer());
        assertNotNull(claims.getId());
        assertDoesNotThrow(() -> UUID.fromString(claims.getId()));
        assertNotNull(claims.getIssuedAt());
        assertNotNull(claims.getExpiration());

        long ttlSeconds = (claims.getExpiration().getTime() - claims.getIssuedAt().getTime()) / 1000L;
        assertTrue(ttlSeconds > 0 && ttlSeconds <= 900L, "Expected TTL <= 900s, got " + ttlSeconds);
    }

    @Test
    void defaultOverloadIncludesDefaultRoleAndUniqueJti() {
        JwtTokenGenerator generator = new JwtTokenGenerator(VALID_SECRET, FIFTEEN_MINUTES_MS, ISSUER);

        String first = generator.generateToken("user-456");
        String second = generator.generateToken("user-456");

        var parser = Jwts.parserBuilder()
                .setSigningKey(Keys.hmacShaKeyFor(VALID_SECRET.getBytes(StandardCharsets.UTF_8)))
                .build();
        Claims firstClaims = parser.parseClaimsJws(first).getBody();
        Claims secondClaims = parser.parseClaimsJws(second).getBody();

        assertEquals("user-456", firstClaims.getSubject());
        assertEquals("USER", firstClaims.get("role", String.class));
        assertEquals(ISSUER, firstClaims.getIssuer());
        assertNotEquals(firstClaims.getId(), secondClaims.getId());
    }

    @Test
    void rejectsVerificationWithDifferentSecret() {
        JwtTokenGenerator generator = new JwtTokenGenerator(VALID_SECRET, FIFTEEN_MINUTES_MS, ISSUER);
        String token = generator.generateToken("user-789", "ADMIN");
        String otherSecret = "another-signing-key-with-at-least-32-utf8-bytes-999";

        assertThrows(SignatureException.class, () -> Jwts.parserBuilder()
                .setSigningKey(Keys.hmacShaKeyFor(otherSecret.getBytes(StandardCharsets.UTF_8)))
                .build()
                .parseClaimsJws(token));
    }
}
