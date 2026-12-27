package com.ruml.ecommerce.core.perfume.entity;

import com.ruml.ecommerce.core.perfume.entity.readmodel.ProductVariantReadModel;
import com.ruml.ecommerce.core.perfume.entity.value.StockStatus;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ProductVariantEntityTest {

    @Test
    void computesAvailableStockAndStockStatus() {
        ProductVariantEntity inStock = new ProductVariantEntity(
                "v-1", "p-1", "100ml_obsidian", "SKU-1", 100,
                new BigDecimal("95.00"), 20, 2, 5, true);
        assertEquals(18, inStock.getAvailableStock());
        assertEquals(StockStatus.IN_STOCK, inStock.getStockStatus());

        ProductVariantEntity lowStock = new ProductVariantEntity(
                "v-2", "p-1", "50ml_amber", "SKU-2", 50,
                new BigDecimal("65.00"), 7, 2, 5, true);
        assertEquals(5, lowStock.getAvailableStock());
        assertEquals(StockStatus.LOW_STOCK, lowStock.getStockStatus());

        ProductVariantEntity outOfStock = new ProductVariantEntity(
                "v-3", "p-1", "collector_gold", "SKU-3", 130,
                new BigDecimal("145.00"), 4, 4, 5, true);
        assertEquals(0, outOfStock.getAvailableStock());
        assertEquals(StockStatus.OUT_OF_STOCK, outOfStock.getStockStatus());

        ProductVariantReadModel readModel = ProductVariantReadModel.from(lowStock);
        assertEquals("SKU-2", readModel.sku());
        assertEquals(50, readModel.volumeMl());
        assertEquals(0, new BigDecimal("65.00").compareTo(readModel.priceJod()));
        assertEquals(5, readModel.availableStock());
        assertEquals(StockStatus.LOW_STOCK, readModel.stockStatus());
    }

    @Test
    void rejectsInvalidVariantArguments() {
        assertThrows(IllegalArgumentException.class, () -> new ProductVariantEntity(
                "v-1", "p-1", "b-1", "", 100, BigDecimal.TEN, 10, 0, 5, true));
        assertThrows(IllegalArgumentException.class, () -> new ProductVariantEntity(
                "v-1", "p-1", "b-1", "SKU-1", 0, BigDecimal.TEN, 10, 0, 5, true));
        assertThrows(IllegalArgumentException.class, () -> new ProductVariantEntity(
                "v-1", "p-1", "b-1", "SKU-1", 100, new BigDecimal("-1"), 10, 0, 5, true));
        assertThrows(IllegalArgumentException.class, () -> new ProductVariantEntity(
                "v-1", "p-1", "b-1", "SKU-1", 100, BigDecimal.TEN, 5, 6, 5, true));
    }
}
