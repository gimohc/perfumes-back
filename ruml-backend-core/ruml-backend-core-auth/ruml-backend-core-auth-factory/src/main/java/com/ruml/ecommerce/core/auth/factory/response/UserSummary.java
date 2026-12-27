package com.ruml.ecommerce.core.auth.factory.response;

public record UserSummary(
        String id,
        String email,
        String name,
        String phone,
        String role
) {}
