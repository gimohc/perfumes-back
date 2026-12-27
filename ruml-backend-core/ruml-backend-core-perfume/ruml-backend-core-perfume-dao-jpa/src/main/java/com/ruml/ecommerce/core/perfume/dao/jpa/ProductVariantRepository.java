package com.ruml.ecommerce.core.perfume.dao.jpa;

import com.ruml.ecommerce.core.perfume.entity.ProductVariantEntity;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ProductVariantRepository extends JpaRepository<ProductVariantEntity, String> {
    Optional<ProductVariantEntity> findBySku(String sku);
    List<ProductVariantEntity> findByPerfumeIdAndIsActiveTrueOrderByPriceJodAsc(String perfumeId);
    List<ProductVariantEntity> findByPerfumeIdInAndIsActiveTrueOrderByPriceJodAsc(Collection<String> perfumeIds);
    Optional<ProductVariantEntity> findByPerfumeIdAndBottleIdAndIsActiveTrue(String perfumeId, String bottleId);
}
