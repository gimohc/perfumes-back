package com.ruml.ecommerce.core.perfume.entity.readmodel;

import com.ruml.ecommerce.core.perfume.entity.ProductVariantEntity;
import com.ruml.ecommerce.core.perfume.entity.value.StockStatus;
import java.math.BigDecimal;

public record ProductVariantReadModel(
        String id,
        String perfumeId,
        String bottleId,
        String sku,
        int volumeMl,
        BigDecimal priceJod,
        int stockQuantity,
        int reservedQuantity,
        int availableStock,
        int lowStockThreshold,
        StockStatus stockStatus,
        boolean isActive
) {
    public static ProductVariantReadModel from(ProductVariantEntity entity) {
        int available = entity.getAvailableStock();
        return new ProductVariantReadModel(
                entity.getId(),
                entity.getPerfumeId(),
                entity.getBottleId(),
                entity.getSku(),
                entity.getVolumeMl(),
                entity.getPriceJod(),
                entity.getStockQuantity(),
                entity.getReservedQuantity(),
                available,
                entity.getLowStockThreshold(),
                StockStatus.compute(available, entity.getLowStockThreshold()),
                entity.isActive()
        );
    }
}
