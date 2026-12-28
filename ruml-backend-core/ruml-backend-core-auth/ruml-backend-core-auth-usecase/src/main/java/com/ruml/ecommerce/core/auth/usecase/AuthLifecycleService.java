package com.ruml.ecommerce.core.auth.usecase;

import com.ruml.ecommerce.core.auth.entity.AuthEntity;
import com.ruml.ecommerce.core.auth.factory.request.RegisterRequest;
import com.ruml.ecommerce.core.auth.factory.request.ResetPasswordRequest;
import com.ruml.ecommerce.core.auth.factory.response.LoginResponse;
import com.ruml.ecommerce.core.auth.factory.response.RefreshTokenRotationResult;
import com.ruml.ecommerce.core.auth.factory.response.UserSummary;
import com.ruml.ecommerce.core.auth.function.PasswordHasher;
import com.ruml.ecommerce.core.auth.function.TokenGenerator;
import com.ruml.ecommerce.core.auth.identity.AuthId;
import com.ruml.ecommerce.core.auth.port.AuthPort;
import com.ruml.ecommerce.core.shared.event.EmailVerificationRequestedEvent;
import com.ruml.ecommerce.core.shared.event.PasswordResetRequestedEvent;
import com.ruml.ecommerce.core.shared.exception.DomainException;
import com.ruml.ecommerce.core.shared.port.EventPublisherPort;
import com.ruml.ecommerce.core.shared.usecase.WelcomePromoIssuer;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContext;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContextHolder;
import com.ruml.ecommerce.core.support.function.EmailSender;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Locale;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class AuthLifecycleService {

    private static final Logger log = LoggerFactory.getLogger(AuthLifecycleService.class);
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final Duration RESET_TOKEN_TTL = Duration.ofMinutes(15);
    private static final int RESET_TOKEN_MINUTES = 15;
    private static final int VERIFICATION_TOKEN_HOURS = 24;

    private final AuthPort authPort;
    private final PasswordHasher passwordHasher;
    private final TokenGenerator tokenGenerator;
    private final RefreshTokenService refreshTokenService;
    private final EmailSender emailSender;
    private final EventPublisherPort eventPublisher;
    private final WelcomePromoIssuer welcomePromoIssuer;

    public AuthLifecycleService(
            AuthPort authPort,
            PasswordHasher passwordHasher,
            TokenGenerator tokenGenerator,
            RefreshTokenService refreshTokenService,
            EmailSender emailSender) {
        this(authPort, passwordHasher, tokenGenerator, refreshTokenService, emailSender, null, null);
    }

    public AuthLifecycleService(
            AuthPort authPort,
            PasswordHasher passwordHasher,
            TokenGenerator tokenGenerator,
            RefreshTokenService refreshTokenService,
            EmailSender emailSender,
            WelcomePromoIssuer welcomePromoIssuer) {
        this(authPort, passwordHasher, tokenGenerator, refreshTokenService, emailSender, null, welcomePromoIssuer);
    }

    public AuthLifecycleService(
            AuthPort authPort,
            PasswordHasher passwordHasher,
            TokenGenerator tokenGenerator,
            RefreshTokenService refreshTokenService,
            EventPublisherPort eventPublisher) {
        this(authPort, passwordHasher, tokenGenerator, refreshTokenService, null, eventPublisher, null);
    }

    public AuthLifecycleService(
            AuthPort authPort,
            PasswordHasher passwordHasher,
            TokenGenerator tokenGenerator,
            RefreshTokenService refreshTokenService,
            EmailSender emailSender,
            EventPublisherPort eventPublisher) {
        this(authPort, passwordHasher, tokenGenerator, refreshTokenService, emailSender, eventPublisher, null);
    }

    public AuthLifecycleService(
            AuthPort authPort,
            PasswordHasher passwordHasher,
            TokenGenerator tokenGenerator,
            RefreshTokenService refreshTokenService,
            EmailSender emailSender,
            EventPublisherPort eventPublisher,
            WelcomePromoIssuer welcomePromoIssuer) {
        this.authPort = authPort;
        this.passwordHasher = passwordHasher;
        this.tokenGenerator = tokenGenerator;
        this.refreshTokenService = refreshTokenService;
        this.emailSender = emailSender;
        this.eventPublisher = eventPublisher;
        this.welcomePromoIssuer = welcomePromoIssuer;
    }

    public AuthSessionIssue register(RegisterRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        if (authPort.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new DomainException("CONFLICT", "An account with this email already exists");
        }

        String id = UUID.randomUUID().toString();
        String passwordHash = passwordHasher.hash(request.password());
        AuthEntity auth = new AuthEntity(
                new AuthId(id),
                normalizedEmail,
                passwordHash,
                AuthEntity.DEFAULT_ROLE,
                trimToNull(request.name()),
                trimToNull(request.phone())
        );
        String verificationToken = generateOpaqueToken();
        auth.issueVerificationToken(
                verificationToken,
                Instant.now().plus(Duration.ofHours(VERIFICATION_TOKEN_HOURS)));
        AuthEntity saved = authPort.save(auth);
        String welcomePromoCode = null;
        if (welcomePromoIssuer != null) {
            RequesterContext ctx = RequesterContextHolder.getContext();
            String locale = (ctx != null && ctx.locale() != null) ? ctx.locale().getLanguage() : "en";
            try {
                welcomePromoCode = welcomePromoIssuer.issueWelcomePromo(saved.getEmail(), locale).orElse(null);
            } catch (RuntimeException ex) {
                log.warn("Failed to issue welcome promo code for '{}': {}", saved.getEmail(), ex.getMessage());
            }
        }
        if (eventPublisher != null) {
            eventPublisher.publish(new EmailVerificationRequestedEvent(
                    saved.getEmail(),
                    saved.getName(),
                    verificationToken,
                    VERIFICATION_TOKEN_HOURS,
                    null,
                    welcomePromoCode));
        } else if (emailSender != null) {
            String emailBody = "Welcome to Ruml Parfum. Verify your email using this token: " + verificationToken;
            if (welcomePromoCode != null) {
                emailBody += "\n\nEnjoy 10% OFF your first bespoke creation with your single-use code: " + welcomePromoCode;
            }
            dispatchEmailSafely(
                    saved.getEmail(),
                    "Verify your Ruml account",
                    emailBody);
        }

        String accessToken = tokenGenerator.generateToken(saved.getId().value(), saved.getRole());
        String refreshToken = refreshTokenService.issueRefreshToken(saved.getId().value());
        return new AuthSessionIssue(accessToken, refreshToken, toUserSummary(saved), welcomePromoCode);
    }

    public String issueRefreshToken(String userId) {
        return refreshTokenService.issueRefreshToken(userId);
    }

    public AuthSessionIssue refresh(String rawRefreshToken) {
        RefreshTokenRotationResult rotation = refreshTokenService.rotateRefreshToken(rawRefreshToken);
        AuthEntity auth = authPort.findById(new AuthId(rotation.userId()))
                .orElseThrow(() -> new DomainException("UNAUTHORIZED", "Account no longer exists"));
        String accessToken = tokenGenerator.generateToken(auth.getId().value(), auth.getRole());
        return new AuthSessionIssue(accessToken, rotation.refreshToken(), toUserSummary(auth));
    }

    public void revokeRefreshToken(String rawRefreshToken) {
        refreshTokenService.revokeRefreshToken(rawRefreshToken);
    }

    public void requestPasswordReset(String email) {
        if (email == null || email.isBlank()) {
            return;
        }
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        authPort.findByEmail(normalizedEmail).ifPresent(auth -> {
            String resetToken = generateOpaqueToken();
            auth.issueResetToken(resetToken, Instant.now().plus(RESET_TOKEN_TTL));
            authPort.save(auth);
            if (eventPublisher != null) {
                eventPublisher.publish(new PasswordResetRequestedEvent(
                        auth.getEmail(),
                        auth.getName(),
                        resetToken,
                        RESET_TOKEN_MINUTES,
                        null));
            } else if (emailSender != null) {
                dispatchEmailSafely(
                        auth.getEmail(),
                        "Reset your Ruml password",
                        "Use this token within 15 minutes to reset your password: " + resetToken);
            }
        });
    }

    public void resetPassword(ResetPasswordRequest request) {
        AuthEntity auth = authPort.findByResetToken(request.token())
                .orElseThrow(() -> new DomainException("INVALID_TOKEN", "Invalid or expired reset token"));
        if (auth.getResetTokenExpiresAt() == null || auth.getResetTokenExpiresAt().isBefore(Instant.now())) {
            auth.clearResetToken();
            authPort.save(auth);
            throw new DomainException("INVALID_TOKEN", "Reset token has expired");
        }
        auth.updatePasswordHash(passwordHasher.hash(request.newPassword()));
        auth.clearResetToken();
        authPort.save(auth);
        refreshTokenService.revokeAllForUser(auth.getId().value());
    }

    public void verifyEmail(String token) {
        AuthEntity auth = authPort.findByVerificationToken(token)
                .orElseThrow(() -> new DomainException("INVALID_TOKEN", "Invalid verification token"));
        if (auth.getVerificationTokenExpiresAt() == null
                || auth.getVerificationTokenExpiresAt().isBefore(Instant.now())) {
            auth.clearVerificationToken();
            authPort.save(auth);
            throw new DomainException("INVALID_TOKEN", "Verification token has expired");
        }
        auth.markEmailVerified();
        authPort.save(auth);
    }

    public static UserSummary toUserSummary(AuthEntity auth) {
        return new UserSummary(
                auth.getId().value(),
                auth.getEmail(),
                auth.getName(),
                auth.getPhone(),
                auth.getRole()
        );
    }

    private void dispatchEmailSafely(String to, String subject, String body) {
        try {
            emailSender.sendEmail(to, subject, body);
        } catch (RuntimeException ex) {
            log.warn("Failed to dispatch auth email for subject='{}': {}", subject, ex.getMessage());
        }
    }

    private static String generateOpaqueToken() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    public record AuthSessionIssue(String accessToken, String refreshToken, UserSummary user, String welcomePromoCode) {
        public AuthSessionIssue(String accessToken, String refreshToken, UserSummary user) {
            this(accessToken, refreshToken, user, null);
        }
    }
}
