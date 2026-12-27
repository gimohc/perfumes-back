package com.ruml.ecommerce.core.auth.function;

public interface TokenGenerator {
    default String generateToken(String userId) {
        return generateToken(userId, "USER");
    }

    String generateToken(String userId, String role);
}
