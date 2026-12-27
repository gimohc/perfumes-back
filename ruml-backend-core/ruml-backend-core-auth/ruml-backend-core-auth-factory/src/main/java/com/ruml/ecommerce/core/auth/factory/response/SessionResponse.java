package com.ruml.ecommerce.core.auth.factory.response;

public record SessionResponse(
        boolean authenticated,
        UserSummary user
) {
    public static SessionResponse unauthenticated() {
        return new SessionResponse(false, null);
    }

    public static SessionResponse authenticated(UserSummary user) {
        return new SessionResponse(true, user);
    }
}
