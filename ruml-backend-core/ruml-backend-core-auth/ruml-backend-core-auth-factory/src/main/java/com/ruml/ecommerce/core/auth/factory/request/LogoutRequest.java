package com.ruml.ecommerce.core.auth.factory.request;

import jakarta.validation.constraints.Size;

public record LogoutRequest(
        @Size(max = 512, message = "Refresh token must not exceed 512 characters")
        String refreshToken
) {
    public LogoutRequest() {
        this(null);
    }
}
