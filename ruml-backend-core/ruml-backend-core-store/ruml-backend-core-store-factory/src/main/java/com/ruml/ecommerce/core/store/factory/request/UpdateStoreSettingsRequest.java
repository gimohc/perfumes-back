package com.ruml.ecommerce.core.store.factory.request;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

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
        String contactPhone,

        @Size(max = 500, message = "Address (EN) must not exceed 500 characters")
        String addressEn,

        @Size(max = 500, message = "Address (AR) must not exceed 500 characters")
        String addressAr,

        Map<String, Object> deliveryFees,

        List<Map<String, Object>> workingHours,

        List<Map<String, Object>> holidays,

        @Size(max = 100, message = "CliQ alias must not exceed 100 characters")
        String cliqAlias,

        @Size(max = 255, message = "CliQ bank (EN) must not exceed 255 characters")
        String cliqBankEn,

        @Size(max = 255, message = "CliQ bank (AR) must not exceed 255 characters")
        String cliqBankAr,

        @Min(value = 1, message = "Car freshener MOQ must be at least 1")
        Integer carFreshenerMoq,

        @Min(value = 1, message = "B2B MOQ must be at least 1")
        Integer b2bMoq,

        Map<String, BigDecimal> freshenerPrices,

        @DecimalMin(value = "0.0000", message = "Tax rate must not be negative")
        @DecimalMax(value = "1.0000", message = "Tax rate must not exceed 1.0000")
        BigDecimal taxRate,

        Boolean taxInclusive,

        @DecimalMin(value = "0.0001", message = "USD exchange rate must be positive")
        BigDecimal usdExchangeRate
) {
    public UpdateStoreSettingsRequest(
            String storeId,
            String currency,
            int minimumOrderQuantity,
            BigDecimal freeShippingThreshold,
            String contactEmail,
            String contactPhone) {
        this(storeId, currency, minimumOrderQuantity, freeShippingThreshold, contactEmail, contactPhone,
                null, null, null, null, null, null, null, null, null, null, null, null, null, null);
    }

    public UpdateStoreSettingsRequest(
            String storeId,
            String currency,
            int minimumOrderQuantity,
            BigDecimal freeShippingThreshold,
            String contactEmail,
            String contactPhone,
            String addressEn,
            String addressAr,
            Map<String, Object> deliveryFees,
            List<Map<String, Object>> workingHours,
            List<Map<String, Object>> holidays,
            String cliqAlias,
            String cliqBankEn,
            String cliqBankAr,
            Integer carFreshenerMoq,
            Integer b2bMoq,
            Map<String, BigDecimal> freshenerPrices) {
        this(storeId, currency, minimumOrderQuantity, freeShippingThreshold, contactEmail, contactPhone,
                addressEn, addressAr, deliveryFees, workingHours, holidays, cliqAlias, cliqBankEn, cliqBankAr,
                carFreshenerMoq, b2bMoq, freshenerPrices, null, null, null);
    }
}
