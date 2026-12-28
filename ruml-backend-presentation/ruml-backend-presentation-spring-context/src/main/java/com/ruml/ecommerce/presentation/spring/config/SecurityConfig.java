package com.ruml.ecommerce.presentation.spring.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ruml.ecommerce.presentation.security.filter.jwt.JwtAuthenticationFilter;
import com.ruml.ecommerce.presentation.spring.filter.RequesterContextFilter;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;
import org.springframework.security.web.util.matcher.AnyRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.servlet.LocaleResolver;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private static final String[] CATALOG_AND_STORE_PATHS = {
        "/api/perfumes", "/api/perfumes/**",
        "/api/bottles", "/api/bottles/**",
        "/api/car-fresheners", "/api/car-fresheners/**",
        "/api/notes", "/api/notes/**",
        "/api/offers", "/api/offers/**",
        "/api/settings/store", "/api/settings/store/**"
    };

    private static final String[] PUBLIC_GET_PATHS = {
        "/api/auth/session",
        "/api/perfumes", "/api/perfumes/**",
        "/api/bottles", "/api/bottles/**",
        "/api/car-fresheners", "/api/car-fresheners/**",
        "/api/notes", "/api/notes/**",
        "/api/offers", "/api/offers/**",
        "/api/reviews", "/api/reviews/**",
        "/api/settings/store", "/api/settings/store/**",
        "/v3/api-docs", "/v3/api-docs/**",
        "/swagger-ui/**", "/swagger-ui.html"
    };

    private static final String[] PUBLIC_AUTH_POST_PATHS = {
        "/api/auth/login", "/api/auth/register", "/api/auth/refresh", "/api/auth/logout",
        "/api/auth/forgot-password", "/api/auth/reset-password", "/api/auth/verify-email",
        "/api/auths/login", "/api/auths/register", "/api/auths/refresh",
        "/api/auths/forgot-password", "/api/auths/reset-password", "/api/auths/verify-email"
    };

    private static final String[] PUBLIC_POST_PATHS = {
        "/api/contact",
        "/api/orders",
        "/api/checkout/quote",
        "/api/promos/validate",
        "/api/newsletter/subscribe",
        "/api/payments/intents",
        "/api/payments/webhook/tap"
    };

    private static final String[] AUTHENTICATED_PATHS = {
        "/api/account/**",
        "/api/auths/session", "/api/auths/logout",
        "/api/cart/**"
    };

    private static final Set<String> SAFE_HTTP_METHODS = Set.of("GET", "HEAD", "TRACE", "OPTIONS");

    private final ObjectMapper objectMapper;
    private final String corsAllowedOrigins;
    private final boolean cookieSecure;

    public SecurityConfig(
            ObjectMapper objectMapper,
            @Value("${CORS_ALLOWED_ORIGINS:${cors.allowed-origins:}}") String corsAllowedOrigins,
            @Value("${security.cookie.secure:true}") boolean cookieSecure) {
        this.objectMapper = objectMapper;
        this.corsAllowedOrigins = corsAllowedOrigins;
        this.cookieSecure = cookieSecure;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            JwtAuthenticationFilter jwtAuthenticationFilter,
            LocaleResolver localeResolver) throws Exception {

        CookieCsrfTokenRepository csrfTokenRepository = CookieCsrfTokenRepository.withHttpOnlyFalse();
        csrfTokenRepository.setCookieCustomizer(cookie -> cookie
                .path("/")
                .sameSite("Lax")
                .secure(cookieSecure));

        CsrfTokenRequestAttributeHandler csrfHandler = new CsrfTokenRequestAttributeHandler();
        csrfHandler.setCsrfRequestAttributeName(null);

        http
                .cors(Customizer.withDefaults())
                .csrf(csrf -> csrf
                        .csrfTokenRepository(csrfTokenRepository)
                        .csrfTokenRequestHandler(csrfHandler)
                        .requireCsrfProtectionMatcher(csrfProtectionMatcher()))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .httpBasic(basic -> basic.disable())
                .formLogin(form -> form.disable())
                .logout(logout -> logout.disable())
                .headers(headers -> headers
                        .contentTypeOptions(Customizer.withDefaults())
                        .frameOptions(HeadersConfigurer.FrameOptionsConfig::deny)
                        .httpStrictTransportSecurity(hsts -> hsts
                                .requestMatcher(AnyRequestMatcher.INSTANCE)
                                .includeSubDomains(true)
                                .maxAgeInSeconds(31536000))
                        .referrerPolicy(referrer -> referrer
                                .policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN)))
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(authenticationEntryPoint())
                        .accessDeniedHandler(accessDeniedHandler()))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers(HttpMethod.POST, PUBLIC_AUTH_POST_PATHS).permitAll()
                        .requestMatchers(HttpMethod.GET, PUBLIC_GET_PATHS).permitAll()
                        .requestMatchers(HttpMethod.POST, PUBLIC_POST_PATHS).permitAll()
                        .requestMatchers(HttpMethod.GET, "/actuator/health", "/actuator/health/**").permitAll()
                        .requestMatchers("/api/admin/**").hasAnyRole("ADMIN", "SUPER_ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/orders/admin").hasAnyRole("ADMIN", "SUPER_ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/b2b/invoices").hasAnyRole("ADMIN", "SUPER_ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/api/b2b/quotes/*/negotiate").hasAnyRole("ADMIN", "SUPER_ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/b2b/quotes/*/approve", "/api/b2b/quotes/*/reject", "/api/b2b/quotes/*/convert-to-order").hasAnyRole("ADMIN", "SUPER_ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/perfumes/*/reviews").authenticated()
                        .requestMatchers(HttpMethod.POST, CATALOG_AND_STORE_PATHS).hasAnyRole("ADMIN", "SUPER_ADMIN")
                        .requestMatchers(HttpMethod.PUT, CATALOG_AND_STORE_PATHS).hasAnyRole("ADMIN", "SUPER_ADMIN")
                        .requestMatchers(HttpMethod.PATCH, CATALOG_AND_STORE_PATHS).hasAnyRole("ADMIN", "SUPER_ADMIN")
                        .requestMatchers(HttpMethod.DELETE, CATALOG_AND_STORE_PATHS).hasAnyRole("ADMIN", "SUPER_ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/api/reviews/**").hasAnyRole("ADMIN", "SUPER_ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/api/reviews/**").hasAnyRole("ADMIN", "SUPER_ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/reviews/**").hasAnyRole("ADMIN", "SUPER_ADMIN")
                        .requestMatchers(AUTHENTICATED_PATHS).authenticated()
                        .anyRequest().authenticated())
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterAfter(new RequesterContextFilter(localeResolver), UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        List<String> origins = parseOrigins(corsAllowedOrigins);
        if (!origins.isEmpty()) {
            config.setAllowedOrigins(origins);
        }
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setExposedHeaders(List.of("X-Correlation-ID"));
        config.setAllowCredentials(true);
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    @Bean
    public AuthenticationEntryPoint authenticationEntryPoint() {
        return (request, response, authException) -> writeProblemDetail(
                request,
                response,
                HttpStatus.UNAUTHORIZED,
                "unauthorized",
                "Unauthorized",
                "Authentication is required to access this resource.");
    }

    @Bean
    public AccessDeniedHandler accessDeniedHandler() {
        return (request, response, accessDeniedException) -> writeProblemDetail(
                request,
                response,
                HttpStatus.FORBIDDEN,
                "forbidden",
                "Forbidden",
                "You do not have permission to access this resource.");
    }

    private RequestMatcher csrfProtectionMatcher() {
        RequestMatcher excludedPaths = new OrRequestMatcher(
                Arrays.stream(PUBLIC_AUTH_POST_PATHS)
                        .map(path -> (RequestMatcher) new AntPathRequestMatcher(path, HttpMethod.POST.name()))
                        .toList());
        RequestMatcher excludedPublicPosts = new OrRequestMatcher(
                Arrays.stream(PUBLIC_POST_PATHS)
                        .map(path -> (RequestMatcher) new AntPathRequestMatcher(path, HttpMethod.POST.name()))
                        .toList());

        return request -> {
            if (SAFE_HTTP_METHODS.contains(request.getMethod())) {
                return false;
            }
            if (excludedPaths.matches(request) || excludedPublicPosts.matches(request)) {
                return false;
            }
            return hasAuthCookie(request);
        };
    }

    private boolean hasAuthCookie(HttpServletRequest request) {
        if (request.getCookies() == null) {
            return false;
        }
        for (Cookie cookie : request.getCookies()) {
            if (JwtAuthenticationFilter.AUTH_COOKIE_NAME.equals(cookie.getName())
                    && cookie.getValue() != null
                    && !cookie.getValue().isBlank()) {
                return true;
            }
        }
        return false;
    }

    private List<String> parseOrigins(String rawOrigins) {
        if (rawOrigins == null || rawOrigins.isBlank()) {
            return Collections.emptyList();
        }
        return Arrays.stream(rawOrigins.split(","))
                .map(String::trim)
                .filter(origin -> !origin.isEmpty())
                .toList();
    }

    private void writeProblemDetail(
            HttpServletRequest request,
            HttpServletResponse response,
            HttpStatus status,
            String errorCode,
            String title,
            String detail) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("type", "https://api.rumlscents.com/errors/" + errorCode);
        body.put("title", title);
        body.put("status", status.value());
        body.put("detail", detail);
        body.put("instance", request.getRequestURI());
        objectMapper.writeValue(response.getOutputStream(), body);
    }
}
