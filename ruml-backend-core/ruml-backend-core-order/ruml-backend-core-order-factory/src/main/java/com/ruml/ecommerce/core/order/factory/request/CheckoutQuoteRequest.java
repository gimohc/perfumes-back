package com.ruml.ecommerce.core.order.factory.request;

import com.ruml.ecommerce.core.order.factory.request.SubmitOrderRequest.CartItemRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;

public record CheckoutQuoteRequest(
        @NotEmpty(message = "Quote items must not be empty")
        @Size(max = 100, message = "Quote must not exceed 100 items")
        @Valid
        List<CartItemRequest> items,

        @Size(max = 64, message = "Country must not exceed 64 characters")
        String country,

        @Size(max = 100, message = "Governorate must not exceed 100 characters")
        String governorate,

        @Size(max = 64, message = "Promo code must not exceed 64 characters")
        String promoCode,

        @Size(max = 10, message = "Display currency must not exceed 10 characters")
        String displayCurrency
) {}
