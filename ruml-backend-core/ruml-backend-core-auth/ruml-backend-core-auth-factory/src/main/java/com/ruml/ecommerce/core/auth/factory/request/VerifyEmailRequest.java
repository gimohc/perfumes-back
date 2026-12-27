package com.ruml.ecommerce.core.auth.factory.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record VerifyEmailRequest(
        @NotBlank(message = "Verification token is required")
        @Size(max = 255, message = "Token must not exceed 255 characters")
        String token
) {}
