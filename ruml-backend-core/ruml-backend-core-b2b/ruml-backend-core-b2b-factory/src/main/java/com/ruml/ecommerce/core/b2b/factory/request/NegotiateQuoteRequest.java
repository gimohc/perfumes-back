package com.ruml.ecommerce.core.b2b.factory.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;

public record NegotiateQuoteRequest(
    @NotBlank(message = "Quote ID is required")
    @Size(max = 128, message = "Quote ID must not exceed 128 characters")
    String quoteId,

    @NotNull(message = "Custom price is required")
    @DecimalMin(value = "0.01", message = "Custom price must be greater than zero")
    BigDecimal customPrice,

    @Min(value = 1, message = "Minimum order quantity must be at least 1")
    @Max(value = 100000, message = "Minimum order quantity must not exceed 100000")
    int minOrderQuantity,

    @NotNull(message = "Expiration date is required")
    @Future(message = "Expiration date must be in the future")
    Instant expirationDate
) {}
