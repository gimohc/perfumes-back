package com.ruml.ecommerce.core.auth.usecase;

import com.ruml.ecommerce.core.auth.entity.AuthEntity;
import com.ruml.ecommerce.core.auth.factory.request.RegisterRequest;
import com.ruml.ecommerce.core.auth.factory.request.ResetPasswordRequest;
import com.ruml.ecommerce.core.auth.factory.response.RefreshTokenRotationResult;
import com.ruml.ecommerce.core.auth.function.PasswordHasher;
import com.ruml.ecommerce.core.auth.function.TokenGenerator;
import com.ruml.ecommerce.core.auth.identity.AuthId;
import com.ruml.ecommerce.core.auth.port.AuthPort;
import com.ruml.ecommerce.core.auth.usecase.AuthLifecycleService.AuthSessionIssue;
import com.ruml.ecommerce.core.shared.event.EmailVerificationRequestedEvent;
import com.ruml.ecommerce.core.shared.event.PasswordResetRequestedEvent;
import com.ruml.ecommerce.core.shared.exception.DomainException;
import com.ruml.ecommerce.core.shared.port.EventPublisherPort;
import com.ruml.ecommerce.core.shared.usecase.WelcomePromoIssuer;
import com.ruml.ecommerce.core.support.function.EmailSender;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthLifecycleServiceTest {

    @Mock
    private AuthPort authPort;

    @Mock
    private PasswordHasher passwordHasher;

    @Mock
    private TokenGenerator tokenGenerator;

    @Mock
    private RefreshTokenService refreshTokenService;

    @Mock
    private EmailSender emailSender;

    @Mock
    private WelcomePromoIssuer welcomePromoIssuer;

    @Mock
    private EventPublisherPort eventPublisher;

    private AuthLifecycleService service() {
        return new AuthLifecycleService(authPort, passwordHasher, tokenGenerator, refreshTokenService, emailSender);
    }

    private AuthLifecycleService eventDrivenService() {
        return new AuthLifecycleService(authPort, passwordHasher, tokenGenerator, refreshTokenService, eventPublisher);
    }

    @Test
    void registerIssuesWelcomePromoCodeAndIncludesItInEmail() {
        when(authPort.existsByEmailIgnoreCase("welcome@ruml.jo")).thenReturn(false);
        when(passwordHasher.hash("StrongPassword123!")).thenReturn("hashed-pw");
        when(authPort.save(any(AuthEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(tokenGenerator.generateToken(anyString(), eq("CUSTOMER"))).thenReturn("access-tok");
        when(refreshTokenService.issueRefreshToken(anyString())).thenReturn("refresh-tok");
        when(welcomePromoIssuer.issueWelcomePromo("welcome@ruml.jo", "en"))
                .thenReturn(Optional.of("WELCOME-USER1234"));

        AuthLifecycleService svc = new AuthLifecycleService(
                authPort, passwordHasher, tokenGenerator, refreshTokenService, emailSender, welcomePromoIssuer);
        AuthSessionIssue issue = svc.register(
                new RegisterRequest("welcome@ruml.jo", "StrongPassword123!", "Sara", null));

        assertEquals("WELCOME-USER1234", issue.welcomePromoCode());
        ArgumentCaptor<String> bodyCaptor = ArgumentCaptor.forClass(String.class);
        verify(emailSender).sendEmail(eq("welcome@ruml.jo"), eq("Verify your Ruml account"), bodyCaptor.capture());
        assertTrue(bodyCaptor.getValue().contains("WELCOME-USER1234"));
    }

    @Test
    void registerCreatesAccountDispatchesVerificationEmailAndIssuesTokens() {
        when(authPort.existsByEmailIgnoreCase("new@ruml.jo")).thenReturn(false);
        when(passwordHasher.hash("StrongPassword123!")).thenReturn("hashed-pw");
        when(authPort.save(any(AuthEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(tokenGenerator.generateToken(anyString(), eq("CUSTOMER"))).thenReturn("access-tok");
        when(refreshTokenService.issueRefreshToken(anyString())).thenReturn("refresh-tok");

        AuthSessionIssue issue = service().register(
                new RegisterRequest("  NEW@Ruml.JO ", "StrongPassword123!", "Sara", "+962790001122"));

        assertEquals("access-tok", issue.accessToken());
        assertEquals("refresh-tok", issue.refreshToken());
        assertEquals("new@ruml.jo", issue.user().email());
        assertEquals("CUSTOMER", issue.user().role());

        ArgumentCaptor<String> bodyCaptor = ArgumentCaptor.forClass(String.class);
        verify(emailSender).sendEmail(eq("new@ruml.jo"), eq("Verify your Ruml account"), bodyCaptor.capture());
        assertTrue(bodyCaptor.getValue().contains("token:"));
    }

    @Test
    void registerRejectsDuplicateEmail() {
        when(authPort.existsByEmailIgnoreCase("dup@ruml.jo")).thenReturn(true);

        DomainException ex = assertThrows(DomainException.class, () -> service().register(
                new RegisterRequest("dup@ruml.jo", "StrongPassword123!", "Dup", null)));

        assertEquals("CONFLICT", ex.getCode());
        verifyNoInteractions(emailSender);
    }

    @Test
    void requestPasswordResetIssuesTokenAndSendsEmailWithoutFailingOnMailError() {
        AuthEntity user = new AuthEntity(new AuthId("u-1"), "buyer@ruml.jo", "hash", "CUSTOMER");
        when(authPort.findByEmail("buyer@ruml.jo")).thenReturn(Optional.of(user));
        doThrow(new RuntimeException("SMTP down")).when(emailSender).sendEmail(anyString(), anyString(), anyString());

        service().requestPasswordReset("  BUYER@Ruml.JO ");

        assertNotNull(user.getResetToken());
        assertNotNull(user.getResetTokenExpiresAt());
        verify(authPort).save(user);
        verify(emailSender).sendEmail(eq("buyer@ruml.jo"), eq("Reset your Ruml password"), anyString());
    }

    @Test
    void requestPasswordResetNoOpsForUnknownOrBlankEmail() {
        when(authPort.findByEmail("missing@ruml.jo")).thenReturn(Optional.empty());

        service().requestPasswordReset("missing@ruml.jo");
        service().requestPasswordReset("   ");

        verify(authPort, never()).save(any());
        verifyNoInteractions(emailSender);
    }

    @Test
    void resetPasswordUpdatesHashClearsTokenAndRevokesSessions() {
        AuthEntity user = new AuthEntity(new AuthId("u-2"), "buyer@ruml.jo", "old-hash", "CUSTOMER");
        user.issueResetToken("tok-valid", Instant.now().plusSeconds(600));
        when(authPort.findByResetToken("tok-valid")).thenReturn(Optional.of(user));
        when(passwordHasher.hash("NewPass123!")).thenReturn("new-hash");

        service().resetPassword(new ResetPasswordRequest("tok-valid", "NewPass123!"));

        assertEquals("new-hash", user.getPasswordHash());
        assertNull(user.getResetToken());
        verify(authPort).save(user);
        verify(refreshTokenService).revokeAllForUser("u-2");
    }

    @Test
    void resetPasswordRejectsExpiredTokenAndClearsIt() {
        AuthEntity user = new AuthEntity(new AuthId("u-3"), "buyer@ruml.jo", "old-hash", "CUSTOMER");
        user.issueResetToken("tok-exp", Instant.now().minusSeconds(60));
        when(authPort.findByResetToken("tok-exp")).thenReturn(Optional.of(user));

        DomainException ex = assertThrows(DomainException.class,
                () -> service().resetPassword(new ResetPasswordRequest("tok-exp", "NewPass123!")));

        assertEquals("INVALID_TOKEN", ex.getCode());
        assertNull(user.getResetToken());
        verify(authPort).save(user);
        verify(refreshTokenService, never()).revokeAllForUser(anyString());
    }

    @Test
    void verifyEmailMarksUserVerified() {
        AuthEntity user = new AuthEntity(new AuthId("u-4"), "buyer@ruml.jo", "hash", "CUSTOMER");
        user.issueVerificationToken("ver-tok", Instant.now().plus(Duration.ofHours(24)));
        when(authPort.findByVerificationToken("ver-tok")).thenReturn(Optional.of(user));

        service().verifyEmail("ver-tok");

        assertTrue(user.isEmailVerified());
        assertNull(user.getVerificationToken());
        assertNull(user.getVerificationTokenExpiresAt());
        verify(authPort).save(user);
    }

    @Test
    void verifyEmailRejectsExpiredTokenAndClearsIt() {
        AuthEntity user = new AuthEntity(new AuthId("u-4b"), "buyer@ruml.jo", "hash", "CUSTOMER");
        user.issueVerificationToken("ver-exp", Instant.now().minusSeconds(60));
        when(authPort.findByVerificationToken("ver-exp")).thenReturn(Optional.of(user));

        DomainException ex = assertThrows(DomainException.class, () -> service().verifyEmail("ver-exp"));

        assertEquals("INVALID_TOKEN", ex.getCode());
        assertTrue(!user.isEmailVerified());
        assertNull(user.getVerificationToken());
        assertNull(user.getVerificationTokenExpiresAt());
        verify(authPort).save(user);
    }

    @Test
    void eventDrivenRegisterPassesWelcomePromoAndPersistsTwentyFourHourExpiry() {
        when(authPort.existsByEmailIgnoreCase("ev@ruml.jo")).thenReturn(false);
        when(passwordHasher.hash("StrongPassword123!")).thenReturn("hashed-pw");
        when(authPort.save(any(AuthEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(tokenGenerator.generateToken(anyString(), eq("CUSTOMER"))).thenReturn("access-tok");
        when(refreshTokenService.issueRefreshToken(anyString())).thenReturn("refresh-tok");
        when(welcomePromoIssuer.issueWelcomePromo("ev@ruml.jo", "en"))
                .thenReturn(Optional.of("WELCOME-EV1234"));

        AuthLifecycleService svc = new AuthLifecycleService(
                authPort, passwordHasher, tokenGenerator, refreshTokenService,
                null, eventPublisher, welcomePromoIssuer);
        Instant before = Instant.now();
        AuthSessionIssue issue = svc.register(
                new RegisterRequest("ev@ruml.jo", "StrongPassword123!", "Sara", "+962790001122"));

        assertEquals("WELCOME-EV1234", issue.welcomePromoCode());
        ArgumentCaptor<AuthEntity> authCaptor = ArgumentCaptor.forClass(AuthEntity.class);
        verify(authPort).save(authCaptor.capture());
        Duration verifyTtl = Duration.between(before, authCaptor.getValue().getVerificationTokenExpiresAt());
        assertTrue(verifyTtl.toHours() >= 23 && verifyTtl.toHours() <= 25);

        ArgumentCaptor<Object> eventCaptor = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher).publish(eventCaptor.capture());
        EmailVerificationRequestedEvent verifyEvent = (EmailVerificationRequestedEvent) eventCaptor.getValue();
        assertEquals("ev@ruml.jo", verifyEvent.email());
        assertEquals(24, verifyEvent.expiresHours());
        assertEquals("WELCOME-EV1234", verifyEvent.welcomePromoCode());
        assertTrue(!verifyEvent.toString().contains(verifyEvent.verificationToken()));

        AuthEntity user = new AuthEntity(new AuthId("u-9"), "ev@ruml.jo", "hash", "CUSTOMER");
        when(authPort.findByEmail("ev@ruml.jo")).thenReturn(Optional.of(user));

        Instant beforeReset = Instant.now();
        svc.requestPasswordReset("ev@ruml.jo");
        Duration ttl = Duration.between(beforeReset, user.getResetTokenExpiresAt());
        assertTrue(ttl.toMinutes() >= 14 && ttl.toMinutes() <= 16);

        ArgumentCaptor<Object> resetCaptor = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher, org.mockito.Mockito.times(2)).publish(resetCaptor.capture());
        PasswordResetRequestedEvent resetEvent = (PasswordResetRequestedEvent) resetCaptor.getAllValues().get(1);
        assertEquals(15, resetEvent.expiresMinutes());
        assertTrue(!resetEvent.toString().contains(resetEvent.resetToken()));
    }

    @Test
    void refreshRotatesTokenAndIssuesNewAccessToken() {
        AuthEntity user = new AuthEntity(new AuthId("u-5"), "buyer@ruml.jo", "hash", "CUSTOMER");
        when(refreshTokenService.rotateRefreshToken("old-rt"))
                .thenReturn(new RefreshTokenRotationResult("u-5", "new-rt"));
        when(authPort.findById(new AuthId("u-5"))).thenReturn(Optional.of(user));
        when(tokenGenerator.generateToken("u-5", "CUSTOMER")).thenReturn("new-at");

        AuthSessionIssue issue = service().refresh("old-rt");

        assertEquals("new-at", issue.accessToken());
        assertEquals("new-rt", issue.refreshToken());
        assertEquals("buyer@ruml.jo", issue.user().email());
    }
}
