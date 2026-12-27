package com.ruml.ecommerce.core.perfume.entity.readmodel;

import java.math.BigDecimal;
import java.util.Map;

public record PerfumeReadModel(
    String id,
    String name,
    BigDecimal price,
    String topNotes,
    String heartNotes,
    String baseNotes,
    int volumeMl,
    String concentration,
    boolean inStock,
    int stockQuantity,
    String titleEn,
    String titleAr,
    String subtitleEn,
    String subtitleAr,
    String family,
    String imageUrl,
    String longevity,
    String sillage,
    boolean isActive,
    BigDecimal rating,
    int reviewCount,
    Map<String, BigDecimal> bottlePrices
) {
    /** Backwards-compatible constructor used by JPQL projections. */
    public PerfumeReadModel(
            String id,
            String name,
            BigDecimal price,
            String topNotes,
            String heartNotes,
            String baseNotes,
            int volumeMl,
            String concentration,
            boolean inStock) {
        this(id, name, price, topNotes, heartNotes, baseNotes, volumeMl, concentration, inStock,
                inStock ? 1 : 0, name, null, null, null, null, null, null, null, true,
                BigDecimal.ZERO, 0, null);
    }
}
