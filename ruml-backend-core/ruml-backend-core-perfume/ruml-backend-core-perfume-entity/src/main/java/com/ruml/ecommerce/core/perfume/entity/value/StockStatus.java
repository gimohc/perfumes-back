package com.ruml.ecommerce.core.perfume.entity.value;

public enum StockStatus {
    IN_STOCK,
    LOW_STOCK,
    OUT_OF_STOCK;

    public static StockStatus compute(int availableStock, int lowStockThreshold) {
        if (availableStock <= 0) {
            return OUT_OF_STOCK;
        }
        if (availableStock <= Math.max(0, lowStockThreshold)) {
            return LOW_STOCK;
        }
        return IN_STOCK;
    }
}
