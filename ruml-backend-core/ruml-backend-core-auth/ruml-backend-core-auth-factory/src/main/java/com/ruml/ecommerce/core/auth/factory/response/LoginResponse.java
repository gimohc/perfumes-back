package com.ruml.ecommerce.core.auth.factory.response;

public record LoginResponse(String token, UserSummary user) {
    public LoginResponse(String token) {
        this(token, null);
    }
}
