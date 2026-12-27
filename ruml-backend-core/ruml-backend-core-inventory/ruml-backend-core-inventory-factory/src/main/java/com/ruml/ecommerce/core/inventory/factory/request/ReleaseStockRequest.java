package com.ruml.ecommerce.core.inventory.factory.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ReleaseStockRequest(
        @NotBlank(message = "Perfume ID is required")
        @Size(max = 128, message = "Perfume ID must not exceed 128 characters")
        String perfumeId,

        @Min(value = 1, message = "Quantity must be at least 1")
        @Max(value = 100000, message = "Quantity must not exceed 100000")
        int quantity
) {}
