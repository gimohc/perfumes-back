package com.ruml.ecommerce.core.auth.usecase;

import com.ruml.ecommerce.core.auth.entity.AuthEntity;
import com.ruml.ecommerce.core.auth.factory.request.LoginRequest;
import com.ruml.ecommerce.core.auth.factory.response.LoginResponse;
import com.ruml.ecommerce.core.auth.function.PasswordHasher;
import com.ruml.ecommerce.core.auth.function.TokenGenerator;
import com.ruml.ecommerce.core.auth.identity.AuthId;
import com.ruml.ecommerce.core.auth.port.AuthPort;
import com.ruml.ecommerce.core.shared.exception.DomainException;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DefaultLoginUseCaseTest {

    @Mock
    private AuthPort authPort;

    @Mock
    private PasswordHasher passwordHasher;

    @Mock
    private TokenGenerator tokenGenerator;

    @Test
    void runsDummyPasswordCheckWhenEmailNotFound() {
        DefaultLoginUseCase useCase = new DefaultLoginUseCase(authPort, passwordHasher, tokenGenerator);
        when(authPort.findByEmail("missing@ruml.jo")).thenReturn(Optional.empty());

        DomainException ex = assertThrows(DomainException.class,
                () -> useCase.execute(new LoginRequest("missing@ruml.jo", "secret")));

        assertEquals("INVALID_CREDENTIALS", ex.getCode());
        assertTrue(DefaultLoginUseCase.DUMMY_BCRYPT_HASH.startsWith("$2b$12$"));
        assertEquals(60, DefaultLoginUseCase.DUMMY_BCRYPT_HASH.length());
        verify(passwordHasher).matches("secret", DefaultLoginUseCase.DUMMY_BCRYPT_HASH);
        verifyNoInteractions(tokenGenerator);
    }

    @Test
    void throwsInvalidCredentialsWhenPasswordMismatch() {
        DefaultLoginUseCase useCase = new DefaultLoginUseCase(authPort, passwordHasher, tokenGenerator);
        AuthEntity auth = new AuthEntity(new AuthId("user-1"), "user@ruml.jo", "$2a$12$storedhash", "CUSTOMER");
        when(authPort.findByEmail("user@ruml.jo")).thenReturn(Optional.of(auth));
        when(passwordHasher.matches("wrong", "$2a$12$storedhash")).thenReturn(false);

        DomainException ex = assertThrows(DomainException.class,
                () -> useCase.execute(new LoginRequest("user@ruml.jo", "wrong")));

        assertEquals("INVALID_CREDENTIALS", ex.getCode());
        verifyNoInteractions(tokenGenerator);
    }

    @Test
    void returnsTokenForValidCredentials() {
        DefaultLoginUseCase useCase = new DefaultLoginUseCase(authPort, passwordHasher, tokenGenerator);
        AuthEntity auth = new AuthEntity(new AuthId("user-1"), "user@ruml.jo", "$2a$12$storedhash", "CUSTOMER");
        when(authPort.findByEmail("user@ruml.jo")).thenReturn(Optional.of(auth));
        when(passwordHasher.matches("correct", "$2a$12$storedhash")).thenReturn(true);
        when(tokenGenerator.generateToken("user-1", "CUSTOMER")).thenReturn("jwt-token");

        LoginResponse response = useCase.execute(new LoginRequest("user@ruml.jo", "correct"));

        assertEquals("jwt-token", response.token());
    }
}
