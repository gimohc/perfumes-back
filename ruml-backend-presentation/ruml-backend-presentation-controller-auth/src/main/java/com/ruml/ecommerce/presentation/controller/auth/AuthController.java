package com.ruml.ecommerce.presentation.controller.auth;

import com.ruml.ecommerce.core.auth.factory.request.ForgotPasswordRequest;
import com.ruml.ecommerce.core.auth.factory.request.GetSessionRequest;
import com.ruml.ecommerce.core.auth.factory.request.LoginRequest;
import com.ruml.ecommerce.core.auth.factory.request.RegisterRequest;
import com.ruml.ecommerce.core.auth.factory.request.ResetPasswordRequest;
import com.ruml.ecommerce.core.auth.factory.request.VerifyEmailRequest;
import com.ruml.ecommerce.core.auth.factory.response.AuthPayloadResponse;
import com.ruml.ecommerce.core.auth.factory.response.GetSessionResponse;
import com.ruml.ecommerce.core.auth.factory.response.LoginResponse;
import com.ruml.ecommerce.core.auth.factory.response.SessionResponse;
import com.ruml.ecommerce.core.auth.factory.response.UserSummary;
import com.ruml.ecommerce.core.auth.usecase.AuthLifecycleService;
import com.ruml.ecommerce.core.auth.usecase.AuthLifecycleService.AuthSessionIssue;
import com.ruml.ecommerce.core.auth.usecase.GetSessionUseCase;
import com.ruml.ecommerce.core.auth.usecase.LoginUseCase;
import com.ruml.ecommerce.core.shared.exception.DomainException;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContext;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContextHolder;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.time.Duration;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Auth", description = "Authentication and session management API")
@RequestMapping("/api/auth")
public class AuthController {

    public static final String AUTH_COOKIE_NAME = "ruml_auth_token";
    public static final String REFRESH_COOKIE_NAME = "ruml_refresh_token";

    private final LoginUseCase loginUseCase;
    private final GetSessionUseCase getSessionUseCase;
    private final AuthLifecycleService authLifecycleService;
    private final boolean cookieSecure;
    private final long tokenExpirationMs;
    private final long refreshExpirationMs;

    public AuthController(
            LoginUseCase loginUseCase,
            GetSessionUseCase getSessionUseCase,
            AuthLifecycleService authLifecycleService,
            @Value("${security.cookie.secure:true}") boolean cookieSecure,
            @Value("${security.jwt.expiration-ms:900000}") long tokenExpirationMs,
            @Value("${security.jwt.refresh-expiration-ms:604800000}") long refreshExpirationMs) {
        this.loginUseCase = loginUseCase;
        this.getSessionUseCase = getSessionUseCase;
        this.authLifecycleService = authLifecycleService;
        this.cookieSecure = cookieSecure;
        this.tokenExpirationMs = tokenExpirationMs;
        this.refreshExpirationMs = refreshExpirationMs;
    }

    @PostMapping("/register")
    @Operation(summary = "Register a new customer account")
    public ResponseEntity<AuthPayloadResponse> register(@Valid @RequestBody RegisterRequest request) {
        AuthSessionIssue issue = authLifecycleService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .header(HttpHeaders.SET_COOKIE, buildAccessCookie(issue.accessToken()).toString())
                .header(HttpHeaders.SET_COOKIE, buildRefreshCookie(issue.refreshToken()).toString())
                .body(new AuthPayloadResponse(issue.user(), issue.welcomePromoCode()));
    }

    @PostMapping("/login")
    @Operation(summary = "Login with email and password")
    public ResponseEntity<AuthPayloadResponse> login(@Valid @RequestBody LoginRequest request) {
        LoginResponse response = loginUseCase.execute(request);
        UserSummary user = response.user();
        String refreshToken = user != null ? authLifecycleService.issueRefreshToken(user.id()) : null;
        ResponseEntity.BodyBuilder builder = ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, buildAccessCookie(response.token()).toString());
        if (refreshToken != null) {
            builder.header(HttpHeaders.SET_COOKIE, buildRefreshCookie(refreshToken).toString());
        }
        return builder.body(new AuthPayloadResponse(user));
    }

    @GetMapping("/session")
    @Operation(summary = "Get current authentication session (always 200)")
    public ResponseEntity<SessionResponse> getSession() {
        RequesterContext context = RequesterContextHolder.getContext();
        if (context == null || context.userId() == null || context.userId().isBlank()) {
            return ResponseEntity.ok(SessionResponse.unauthenticated());
        }
        try {
            GetSessionResponse session = getSessionUseCase.execute(new GetSessionRequest(context.userId()));
            UserSummary user = new UserSummary(
                    session.id(),
                    session.email(),
                    session.name(),
                    session.phone(),
                    session.role()
            );
            return ResponseEntity.ok(SessionResponse.authenticated(user));
        } catch (DomainException e) {
            return ResponseEntity.ok(SessionResponse.unauthenticated());
        }
    }

    @PostMapping("/refresh")
    @Operation(summary = "Rotate refresh token and issue new auth cookies")
    public ResponseEntity<AuthPayloadResponse> refresh(HttpServletRequest request) {
        String rawRefreshToken = extractCookie(request, REFRESH_COOKIE_NAME);
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw new DomainException("INVALID_CREDENTIALS", "Refresh token cookie is missing");
        }
        AuthSessionIssue issue = authLifecycleService.refresh(rawRefreshToken);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, buildAccessCookie(issue.accessToken()).toString())
                .header(HttpHeaders.SET_COOKIE, buildRefreshCookie(issue.refreshToken()).toString())
                .body(new AuthPayloadResponse(issue.user()));
    }

    @PostMapping("/logout")
    @Operation(summary = "Logout and clear authentication cookies")
    public ResponseEntity<Void> logout(HttpServletRequest request) {
        String rawRefreshToken = extractCookie(request, REFRESH_COOKIE_NAME);
        if (rawRefreshToken != null && !rawRefreshToken.isBlank()) {
            authLifecycleService.revokeRefreshToken(rawRefreshToken);
        }
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, clearCookie(AUTH_COOKIE_NAME).toString())
                .header(HttpHeaders.SET_COOKIE, clearCookie(REFRESH_COOKIE_NAME).toString())
                .build();
    }

    @PostMapping("/forgot-password")
    @Operation(summary = "Request a password reset token")
    public ResponseEntity<Map<String, Object>> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        authLifecycleService.requestPasswordReset(request.email());
        return ResponseEntity.accepted().body(Map.of(
                "accepted", true,
                "message", "If an account exists for that email, password reset instructions have been queued."
        ));
    }

    @PostMapping("/reset-password")
    @Operation(summary = "Reset password using a valid reset token")
    public ResponseEntity<Map<String, Object>> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        authLifecycleService.resetPassword(request);
        return ResponseEntity.ok(Map.of(
                "reset", true,
                "message", "Password has been reset successfully."
        ));
    }

    @PostMapping("/verify-email")
    @Operation(summary = "Verify user email using a verification token")
    public ResponseEntity<Map<String, Object>> verifyEmail(@Valid @RequestBody VerifyEmailRequest request) {
        authLifecycleService.verifyEmail(request.token());
        return ResponseEntity.ok(Map.of(
                "verified", true,
                "message", "Email verified successfully."
        ));
    }

    private ResponseCookie buildAccessCookie(String token) {
        return ResponseCookie.from(AUTH_COOKIE_NAME, token)
                .httpOnly(true)
                .secure(cookieSecure)
                .sameSite("Lax")
                .path("/")
                .maxAge(Duration.ofMillis(tokenExpirationMs))
                .build();
    }

    private ResponseCookie buildRefreshCookie(String token) {
        return ResponseCookie.from(REFRESH_COOKIE_NAME, token)
                .httpOnly(true)
                .secure(cookieSecure)
                .sameSite("Lax")
                .path("/api/auth")
                .maxAge(Duration.ofMillis(refreshExpirationMs))
                .build();
    }

    private ResponseCookie clearCookie(String name) {
        String path = REFRESH_COOKIE_NAME.equals(name) ? "/api/auth" : "/";
        return ResponseCookie.from(name, "")
                .httpOnly(true)
                .secure(cookieSecure)
                .sameSite("Lax")
                .path(path)
                .maxAge(Duration.ZERO)
                .build();
    }

    private static String extractCookie(HttpServletRequest request, String name) {
        if (request.getCookies() == null) {
            return null;
        }
        for (Cookie cookie : request.getCookies()) {
            if (name.equals(cookie.getName())) {
                return cookie.getValue();
            }
        }
        return null;
    }
}
