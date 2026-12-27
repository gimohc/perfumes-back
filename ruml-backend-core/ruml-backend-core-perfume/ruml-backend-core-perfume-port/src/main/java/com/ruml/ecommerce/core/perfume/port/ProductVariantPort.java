package com.ruml.ecommerce.core.perfume.port;

import com.ruml.ecommerce.core.perfume.entity.ProductVariantEntity;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ProductVariantPort {
    Optional<ProductVariantEntity> findById(String id);
    Optional<ProductVariantEntity> findBySku(String sku);
    List<ProductVariantEntity> findActiveByPerfumeId(String perfumeId);
    Optional<ProductVariantEntity> findActiveByPerfumeIdAndBottleId(String perfumeId, String bottleId);
    default Optional<String> findActiveIdByPerfumeIdAndBottleId(String perfumeId, String bottleId) {
        return findActiveByPerfumeIdAndBottleId(perfumeId, bottleId).map(ProductVariantEntity::getId);
    }
    List<ProductVariantEntity> findAllByIdInForUpdate(Collection<String> ids);
    Optional<ProductVariantEntity> findByIdForUpdate(String id);
    ProductVariantEntity save(ProductVariantEntity variant);
}
