package com.ruml.ecommerce.core.store.entity.readmodel;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public record StoreReadModel(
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
        int carFreshenerMoq,
        int b2bMoq,
        Map<String, BigDecimal> freshenerPrices,
        BigDecimal taxRate,
        boolean taxInclusive,
        BigDecimal usdExchangeRate
) {
    public StoreReadModel(
            String storeId,
            String currency,
            int minimumOrderQuantity,
            BigDecimal freeShippingThreshold,
            String contactEmail,
            String contactPhone) {
        this(storeId, currency, minimumOrderQuantity, freeShippingThreshold, contactEmail, contactPhone,
                null, null, null, null, null, null, null, null, 10, 50, null,
                new BigDecimal("0.1600"), false, new BigDecimal("1.4100"));
    }

    public StoreReadModel(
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
            int carFreshenerMoq,
            int b2bMoq,
            Map<String, BigDecimal> freshenerPrices) {
        this(storeId, currency, minimumOrderQuantity, freeShippingThreshold, contactEmail, contactPhone,
                addressEn, addressAr, deliveryFees, workingHours, holidays, cliqAlias, cliqBankEn, cliqBankAr,
                carFreshenerMoq, b2bMoq, freshenerPrices,
                new BigDecimal("0.1600"), false, new BigDecimal("1.4100"));
    }
}
