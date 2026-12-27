package com.ruml.ecommerce.core.auth.usecase;

import com.ruml.ecommerce.core.auth.factory.request.LogoutRequest;
import com.ruml.ecommerce.core.auth.factory.response.LogoutResponse;

public class DefaultLogoutUseCase implements LogoutUseCase {

    private final RefreshTokenService refreshTokenService;

    public DefaultLogoutUseCase(RefreshTokenService refreshTokenService) {
        this.refreshTokenService = refreshTokenService;
    }

    @Override
    public LogoutResponse execute(LogoutRequest input) {
        if (input != null && input.refreshToken() != null && !input.refreshToken().isBlank()) {
            refreshTokenService.revokeRefreshToken(input.refreshToken());
        }
        return new LogoutResponse();
    }
}
