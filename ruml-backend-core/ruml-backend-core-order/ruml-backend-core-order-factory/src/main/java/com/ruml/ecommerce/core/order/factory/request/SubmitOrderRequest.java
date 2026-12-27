package com.ruml.ecommerce.core.order.factory.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;

public record SubmitOrderRequest(
        @Size(max = 128, message = "Customer ID must not exceed 128 characters")
        String customerId,

        @NotEmpty(message = "Order items must not be empty")
        @Size(max = 100, message = "Order must not exceed 100 items")
        @Valid
        List<CartItemRequest> items
) {
    public record CartItemRequest(
            @NotBlank(message = "Perfume ID is required")
            @Size(max = 128, message = "Perfume ID must not exceed 128 characters")
            String perfumeId,

            @Min(value = 1, message = "Quantity must be at least 1")
            @Max(value = 1000, message = "Quantity must not exceed 1000")
            int quantity
    ) {}
}
