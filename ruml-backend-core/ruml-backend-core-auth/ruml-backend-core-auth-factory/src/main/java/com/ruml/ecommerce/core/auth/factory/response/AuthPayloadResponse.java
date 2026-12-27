package com.ruml.ecommerce.core.auth.factory.response;

public record AuthPayloadResponse(
        UserSummary user,
        String welcomePromoCode
) {
    public AuthPayloadResponse(UserSummary user) {
        this(user, null);
    }
}
