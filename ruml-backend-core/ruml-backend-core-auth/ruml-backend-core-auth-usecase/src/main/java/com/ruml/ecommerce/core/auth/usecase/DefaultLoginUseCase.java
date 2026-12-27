package com.ruml.ecommerce.core.auth.usecase;

import com.ruml.ecommerce.core.auth.entity.AuthEntity;
import com.ruml.ecommerce.core.auth.factory.request.LoginRequest;
import com.ruml.ecommerce.core.auth.factory.response.LoginResponse;
import com.ruml.ecommerce.core.auth.factory.response.UserSummary;
import com.ruml.ecommerce.core.auth.function.PasswordHasher;
import com.ruml.ecommerce.core.auth.function.TokenGenerator;
import com.ruml.ecommerce.core.auth.port.AuthPort;
import com.ruml.ecommerce.core.shared.exception.DomainException;
import java.util.Optional;

public class DefaultLoginUseCase implements LoginUseCase {

    // Pre-computed BCrypt cost-12 hash used to equalize login timing when the account does not exist.
    static final String DUMMY_BCRYPT_HASH = "$2b$12$TdGVPtgtb1PReVYguIZqzOgCGCLd/bReRrf7ySdpz2VnHbiEIkfnS";

    private final AuthPort authPort;
    private final PasswordHasher passwordHasher;
    private final TokenGenerator tokenGenerator;

    public DefaultLoginUseCase(AuthPort authPort, PasswordHasher passwordHasher, TokenGenerator tokenGenerator) {
        this.authPort = authPort;
        this.passwordHasher = passwordHasher;
        this.tokenGenerator = tokenGenerator;
    }

    @Override
    public LoginResponse execute(LoginRequest input) {
        String rawPassword = input.password() != null ? input.password() : "";
        Optional<AuthEntity> authOptional = authPort.findByEmail(input.email());
        if (authOptional.isEmpty()) {
            passwordHasher.matches(rawPassword, DUMMY_BCRYPT_HASH);
            throw new DomainException("INVALID_CREDENTIALS", "Invalid email or password");
        }

        AuthEntity auth = authOptional.get();
        if (!passwordHasher.matches(rawPassword, auth.getPasswordHash())) {
            throw new DomainException("INVALID_CREDENTIALS", "Invalid email or password");
        }

        String token = tokenGenerator.generateToken(auth.getId().value(), auth.getRole());
        UserSummary user = new UserSummary(
                auth.getId().value(),
                auth.getEmail(),
                auth.getName(),
                auth.getPhone(),
                auth.getRole());
        return new LoginResponse(token, user);
    }
}
