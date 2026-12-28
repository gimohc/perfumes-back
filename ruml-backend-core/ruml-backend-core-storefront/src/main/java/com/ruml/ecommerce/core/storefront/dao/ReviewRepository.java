package com.ruml.ecommerce.core.storefront.dao;

import com.ruml.ecommerce.core.storefront.entity.ReviewEntity;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface ReviewRepository extends JpaRepository<ReviewEntity, String> {
    @Query("SELECT r FROM ReviewEntity r " +
           "WHERE (CAST(:perfumeId AS string) IS NULL OR r.perfumeId = CAST(:perfumeId AS string)) " +
           "AND (CAST(:status AS string) IS NULL OR UPPER(r.status) = UPPER(CAST(:status AS string)))")
    Page<ReviewEntity> search(
            @Param("perfumeId") String perfumeId,
            @Param("status") String status,
            Pageable pageable);

    boolean existsByUserIdAndPerfumeId(String userId, String perfumeId);

    List<ReviewEntity> findByPerfumeIdAndStatusIgnoreCase(String perfumeId, String status);
}
