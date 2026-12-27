package com.ruml.ecommerce.presentation.controller.auth;

import org.springframework.web.bind.annotation.RestController;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Operation;
import com.ruml.ecommerce.core.auth.factory.request.GetSessionRequest;
import com.ruml.ecommerce.core.auth.factory.request.LoginRequest;
import com.ruml.ecommerce.core.auth.factory.response.GetSessionResponse;
import com.ruml.ecommerce.core.auth.factory.response.LoginResponse;
import com.ruml.ecommerce.core.auth.usecase.GetSessionUseCase;
import com.ruml.ecommerce.core.auth.usecase.LoginUseCase;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContext;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContextHolder;
import jakarta.validation.Valid;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;

@RestController
@Tag(name = "Auth", description = "Auth management API")
@RequestMapping("/api/auths")
public class AuthController {

    private static final String AUTH_COOKIE_NAME = "ruml_auth_token";

    private final LoginUseCase loginUseCase;
    private final GetSessionUseCase getSessionUseCase;
    private final boolean cookieSecure;
    private final long tokenExpirationMs;

    public AuthController(
            LoginUseCase loginUseCase,
            GetSessionUseCase getSessionUseCase,
            @Value("${security.cookie.secure:true}") boolean cookieSecure,
            @Value("${security.jwt.expiration-ms:900000}") long tokenExpirationMs) {
        this.loginUseCase = loginUseCase;
        this.getSessionUseCase = getSessionUseCase;
        this.cookieSecure = cookieSecure;
        this.tokenExpirationMs = tokenExpirationMs;
    }

    @PostMapping("/login")
    @Operation(summary = "Login user")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        LoginResponse response = loginUseCase.execute(request);
        ResponseCookie cookie = ResponseCookie.from(AUTH_COOKIE_NAME, response.token())
                .httpOnly(true)
                .secure(cookieSecure)
                .sameSite("Lax")
                .path("/")
                .maxAge(Duration.ofMillis(tokenExpirationMs))
                .build();
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(response);
    }

    @GetMapping("/session")
    @Operation(summary = "Get current session details")
    public ResponseEntity<GetSessionResponse> getSession() {
        RequesterContext context = RequesterContextHolder.getContext();
        String userId = (context != null) ? context.userId() : null;
        
        GetSessionResponse response = getSessionUseCase.execute(new GetSessionRequest(userId));
        return ResponseEntity.ok(response);
    }
}
