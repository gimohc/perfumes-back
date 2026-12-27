package com.ruml.ecommerce.core.auth.function.impl;

import com.ruml.ecommerce.core.auth.function.TokenGenerator;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class JwtTokenGenerator implements TokenGenerator {

    private static final int MIN_SECRET_BYTES = 32;
    private static final long DEFAULT_EXPIRATION_MS = 900_000L; // 15 minutes
    private static final String DEFAULT_ROLE = "USER";

    private final SecretKey secretKey;
    private final long expirationMs;
    private final String issuer;

    public JwtTokenGenerator(
            @Value("${security.jwt.secret:}") String secret,
            @Value("${security.jwt.expiration-ms:900000}") long expirationMs,
            @Value("${security.jwt.issuer:ruml-api}") String issuer) {
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("security.jwt.secret (JWT_SECRET) must be configured and at least 32 UTF-8 bytes");
        }
        byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException(
                    "security.jwt.secret (JWT_SECRET) must be at least 32 UTF-8 bytes, got " + keyBytes.length);
        }
        if (expirationMs <= 0) {
            throw new IllegalStateException("security.jwt.expiration-ms must be positive");
        }
        if (issuer == null || issuer.isBlank()) {
            throw new IllegalStateException("security.jwt.issuer must not be blank");
        }
        this.secretKey = Keys.hmacShaKeyFor(keyBytes);
        this.expirationMs = expirationMs;
        this.issuer = issuer;
    }

    @Override
    public String generateToken(String userId) {
        return generateToken(userId, DEFAULT_ROLE);
    }

    @Override
    public String generateToken(String userId, String role) {
        if (userId == null || userId.isBlank()) {
            throw new IllegalArgumentException("userId must not be blank");
        }
        String effectiveRole = (role == null || role.isBlank()) ? DEFAULT_ROLE : role;
        Instant now = Instant.now();
        return Jwts.builder()
                .setSubject(userId)
                .setIssuer(issuer)
                .setId(UUID.randomUUID().toString())
                .claim("role", effectiveRole)
                .setIssuedAt(Date.from(now))
                .setExpiration(Date.from(now.plusMillis(expirationMs)))
                .signWith(secretKey, SignatureAlgorithm.HS256)
                .compact();
    }
}
