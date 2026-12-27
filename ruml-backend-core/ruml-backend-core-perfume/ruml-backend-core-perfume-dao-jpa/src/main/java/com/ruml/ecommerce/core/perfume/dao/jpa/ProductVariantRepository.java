package com.ruml.ecommerce.core.perfume.dao.jpa;

import com.ruml.ecommerce.core.perfume.entity.ProductVariantEntity;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface ProductVariantRepository extends JpaRepository<ProductVariantEntity, String> {
    Optional<ProductVariantEntity> findBySku(String sku);
    List<ProductVariantEntity> findByPerfumeIdAndIsActiveTrueOrderByPriceJodAsc(String perfumeId);
    List<ProductVariantEntity> findByPerfumeIdInAndIsActiveTrueOrderByPriceJodAsc(Collection<String> perfumeIds);
    Optional<ProductVariantEntity> findByPerfumeIdAndBottleIdAndIsActiveTrue(String perfumeId, String bottleId);

    @Query("SELECT v.id FROM ProductVariantEntity v WHERE v.perfumeId = :perfumeId AND v.bottleId = :bottleId AND v.isActive = true")
    Optional<String> findActiveIdByPerfumeIdAndBottleId(
            @Param("perfumeId") String perfumeId,
            @Param("bottleId") String bottleId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT v FROM ProductVariantEntity v WHERE v.id IN :ids ORDER BY v.id ASC")
    List<ProductVariantEntity> findAllByIdInForUpdate(@Param("ids") Collection<String> ids);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT v FROM ProductVariantEntity v WHERE v.id = :id")
    Optional<ProductVariantEntity> findByIdForUpdate(@Param("id") String id);
}
