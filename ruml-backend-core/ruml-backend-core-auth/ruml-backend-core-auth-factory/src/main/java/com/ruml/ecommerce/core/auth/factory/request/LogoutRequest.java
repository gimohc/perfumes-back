package com.ruml.ecommerce.core.auth.factory.request;

public record LogoutRequest(String refreshToken) {
    public LogoutRequest() {
        this(null);
    }
}
