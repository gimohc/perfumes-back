package com.ruml.ecommerce.core.auth.factory.response;

public record GetSessionResponse(
        String id,
        String email,
        String role,
        String name,
        String phone,
        boolean emailVerified
) {
    public GetSessionResponse(String id, String email, String role) {
        this(id, email, role, null, null, false);
    }
}
