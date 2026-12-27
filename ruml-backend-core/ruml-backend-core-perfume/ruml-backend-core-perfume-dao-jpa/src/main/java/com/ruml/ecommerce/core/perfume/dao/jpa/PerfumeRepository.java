package com.ruml.ecommerce.core.perfume.dao.jpa;

import com.ruml.ecommerce.core.perfume.entity.PerfumeEntity;
import com.ruml.ecommerce.core.perfume.identity.PerfumeId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.ruml.ecommerce.core.perfume.entity.readmodel.PerfumeReadModel;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;

@Repository
public interface PerfumeRepository extends JpaRepository<PerfumeEntity, PerfumeId> {
    
    @Query("SELECT new com.ruml.ecommerce.core.perfume.entity.readmodel.PerfumeReadModel(" +
           "p.id.value, p.name, p.price, p.scentProfile.topNotes, p.scentProfile.heartNotes, p.scentProfile.baseNotes, " +
           "p.volume.milliliters, CAST(p.concentration AS string), " +
           "CASE WHEN p.stockQuantity > 0 THEN true ELSE false END) " +
           "FROM PerfumeEntity p")
    List<PerfumeReadModel> findAllReadModels();

    @Query("SELECT p FROM PerfumeEntity p " +
           "WHERE (:includeInactive = true OR p.isActive = true) " +
           "AND (CAST(:family AS string) IS NULL OR LOWER(p.family) = LOWER(CAST(:family AS string))) " +
           "AND (CAST(:q AS string) IS NULL OR LOWER(p.name) LIKE LOWER(CONCAT('%', CAST(:q AS string), '%')) " +
           "OR LOWER(COALESCE(p.titleEn, '')) LIKE LOWER(CONCAT('%', CAST(:q AS string), '%')) " +
           "OR LOWER(COALESCE(p.titleAr, '')) LIKE LOWER(CONCAT('%', CAST(:q AS string), '%')) " +
           "OR LOWER(COALESCE(p.scentProfile.topNotes, '')) LIKE LOWER(CONCAT('%', CAST(:q AS string), '%')) " +
           "OR LOWER(COALESCE(p.scentProfile.heartNotes, '')) LIKE LOWER(CONCAT('%', CAST(:q AS string), '%')) " +
           "OR LOWER(COALESCE(p.scentProfile.baseNotes, '')) LIKE LOWER(CONCAT('%', CAST(:q AS string), '%')))")
    Page<PerfumeEntity> search(
            @Param("q") String q,
            @Param("family") String family,
            @Param("includeInactive") boolean includeInactive,
            Pageable pageable);

    @Query("SELECT DISTINCT p.family FROM PerfumeEntity p WHERE p.family IS NOT NULL AND p.isActive = true ORDER BY p.family")
    List<String> findDistinctActiveFamilies();
}
