package com.ruml.ecommerce.core.b2b.factory.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;

public record SubmitQuoteRequest(
        @NotBlank(message = "Customer email is required")
        @Email(message = "Customer email must be valid")
        @Size(max = 254, message = "Customer email must not exceed 254 characters")
        String customerEmail,

        @NotBlank(message = "Company name is required")
        @Size(max = 200, message = "Company name must not exceed 200 characters")
        String companyName,

        @NotEmpty(message = "Quote items must not be empty")
        @Size(max = 100, message = "Quote must not exceed 100 items")
        @Valid
        List<QuoteItemRequest> items
) {
    public record QuoteItemRequest(
            @NotBlank(message = "Perfume ID is required")
            @Size(max = 128, message = "Perfume ID must not exceed 128 characters")
            String perfumeId,

            @Min(value = 1, message = "Quantity must be at least 1")
            @Max(value = 100000, message = "Quantity must not exceed 100000")
            int quantity
    ) {}
}
