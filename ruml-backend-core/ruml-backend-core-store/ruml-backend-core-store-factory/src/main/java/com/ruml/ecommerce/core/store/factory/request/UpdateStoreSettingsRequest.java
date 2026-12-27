package com.ruml.ecommerce.core.store.factory.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record UpdateStoreSettingsRequest(
        @Size(max = 128, message = "Store ID must not exceed 128 characters")
        String storeId,

        @NotBlank(message = "Currency is required")
        @Size(min = 3, max = 3, message = "Currency must be a 3-letter ISO code")
        String currency,

        @Min(value = 1, message = "Minimum order quantity must be at least 1")
        @Max(value = 100000, message = "Minimum order quantity must not exceed 100000")
        int minimumOrderQuantity,

        @NotNull(message = "Free shipping threshold is required")
        @DecimalMin(value = "0.00", message = "Free shipping threshold must not be negative")
        BigDecimal freeShippingThreshold,

        @NotBlank(message = "Contact email is required")
        @Email(message = "Contact email must be valid")
        @Size(max = 254, message = "Contact email must not exceed 254 characters")
        String contactEmail,

        @NotBlank(message = "Contact phone is required")
        @Size(max = 32, message = "Contact phone must not exceed 32 characters")
        String contactPhone
) {}
