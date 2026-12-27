package com.ruml.ecommerce.core.storefront.dao;

import com.ruml.ecommerce.core.storefront.entity.ScentNoteEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface ScentNoteRepository extends JpaRepository<ScentNoteEntity, String> {
    @Query("SELECT n FROM ScentNoteEntity n " +
           "WHERE (:includeInactive = true OR n.isActive = true) " +
           "AND (CAST(:category AS string) IS NULL OR LOWER(n.category) = LOWER(CAST(:category AS string))) " +
           "AND (CAST(:family AS string) IS NULL OR LOWER(n.family) = LOWER(CAST(:family AS string)))")
    Page<ScentNoteEntity> search(
            @Param("category") String category,
            @Param("family") String family,
            @Param("includeInactive") boolean includeInactive,
            Pageable pageable);
}
