package com.ruml.ecommerce.presentation.spring.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ruml.ecommerce.presentation.security.filter.jwt.JwtAuthenticationFilter;
import com.ruml.ecommerce.presentation.spring.filter.CorrelationIdFilter;
import com.ruml.ecommerce.presentation.spring.filter.RateLimitingFilter;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class FilterConfig {

    @Bean
    public FilterRegistrationBean<JwtAuthenticationFilter> jwtAuthenticationFilterRegistration(
            JwtAuthenticationFilter jwtAuthenticationFilter) {
        FilterRegistrationBean<JwtAuthenticationFilter> registrationBean = new FilterRegistrationBean<>();
        registrationBean.setFilter(jwtAuthenticationFilter);
        // Wired directly into Spring Security's SecurityFilterChain; disable raw servlet auto-registration.
        registrationBean.setEnabled(false);
        return registrationBean;
    }

    @Bean
    public FilterRegistrationBean<CorrelationIdFilter> correlationIdFilter() {
        FilterRegistrationBean<CorrelationIdFilter> registrationBean = new FilterRegistrationBean<>();
        registrationBean.setFilter(new CorrelationIdFilter());
        registrationBean.addUrlPatterns("/*");
        registrationBean.setOrder(1); // Run very early to ensure all logs have a correlation ID
        return registrationBean;
    }

    @Bean
    public FilterRegistrationBean<RateLimitingFilter> rateLimitingFilter(ObjectMapper objectMapper) {
        FilterRegistrationBean<RateLimitingFilter> registrationBean = new FilterRegistrationBean<>();
        registrationBean.setFilter(new RateLimitingFilter(objectMapper));
        registrationBean.addUrlPatterns("/*");
        registrationBean.setOrder(2); // Run right after correlation ID filter
        return registrationBean;
    }
}
