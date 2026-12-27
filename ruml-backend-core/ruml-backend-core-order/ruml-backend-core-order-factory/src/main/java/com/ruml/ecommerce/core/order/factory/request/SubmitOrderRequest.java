package com.ruml.ecommerce.core.order.factory.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

public record SubmitOrderRequest(
        @Size(max = 128, message = "Customer ID must not exceed 128 characters")
        String customerId,

        @NotEmpty(message = "Order items must not be empty")
        @Size(max = 100, message = "Order must not exceed 100 items")
        @Valid
        List<CartItemRequest> items,

        @Size(max = 64, message = "Country must not exceed 64 characters")
        String country,

        @Size(max = 100, message = "Governorate must not exceed 100 characters")
        String governorate,

        @Size(max = 100, message = "City must not exceed 100 characters")
        String city,

        @Size(max = 500, message = "Street address must not exceed 500 characters")
        String streetAddress,

        @Size(max = 255, message = "Customer name must not exceed 255 characters")
        String customerName,

        @Email(message = "Customer email must be valid")
        @Size(max = 255, message = "Customer email must not exceed 255 characters")
        String customerEmail,

        @Size(max = 50, message = "Customer phone must not exceed 50 characters")
        String customerPhone,

        @Size(max = 64, message = "Promo code must not exceed 64 characters")
        String promoCode,

        @Size(max = 10, message = "Display currency must not exceed 10 characters")
        String displayCurrency
) {
    /** Backwards-compatible constructor for legacy order requests. */
    public SubmitOrderRequest(String customerId, List<CartItemRequest> items) {
        this(customerId, items, null, null, null, null, null, null, null, null, null);
    }

    public record CartItemRequest(
            @Size(max = 128, message = "Perfume ID must not exceed 128 characters")
            String perfumeId,

            @Size(max = 128, message = "Variant ID must not exceed 128 characters")
            String variantId,

            @Size(max = 128, message = "Car freshener ID must not exceed 128 characters")
            String carFreshenerId,

            @Size(max = 128, message = "Offer ID must not exceed 128 characters")
            String offerId,

            @Min(value = 1, message = "Quantity must be at least 1")
            @Max(value = 1000, message = "Quantity must not exceed 1000")
            int quantity,

            @Valid
            CustomizationRequest customization
    ) {
        /** Backwards-compatible constructor for legacy perfume-only requests. */
        public CartItemRequest(String perfumeId, int quantity) {
            this(perfumeId, null, null, null, quantity, null);
        }
    }

    public record CustomizationRequest(
            @Size(max = 100, message = "Decoration type must not exceed 100 characters")
            String decorationType,

            @Size(max = 24, message = "Engraving text must not exceed 24 characters")
            String engravingText,

            @Size(max = 1024, message = "Front image URL must not exceed 1024 characters")
            @Pattern(
                    regexp = "^(https://[^\\s]+|/[^/\\s][^\\s]*)$",
                    message = "Front image URL must be a valid HTTPS or relative path")
            String frontImageUrl,

            @Size(max = 1024, message = "Back image URL must not exceed 1024 characters")
            @Pattern(
                    regexp = "^(https://[^\\s]+|/[^/\\s][^\\s]*)$",
                    message = "Back image URL must be a valid HTTPS or relative path")
            String backImageUrl,

            @Size(max = 50, message = "Hole position must not exceed 50 characters")
            String holePosition,

            @Size(max = 255, message = "Bottle ID must not exceed 255 characters")
            String bottleId
    ) {}
}
