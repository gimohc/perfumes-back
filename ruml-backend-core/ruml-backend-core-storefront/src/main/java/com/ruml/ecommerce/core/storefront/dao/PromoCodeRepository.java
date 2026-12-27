package com.ruml.ecommerce.core.storefront.dao;

import com.ruml.ecommerce.core.storefront.entity.PromoCodeEntity;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface PromoCodeRepository extends JpaRepository<PromoCodeEntity, String> {

    @Query("SELECT p FROM PromoCodeEntity p WHERE LOWER(p.code) = LOWER(:code)")
    Optional<PromoCodeEntity> findByCodeIgnoreCase(@Param("code") String code);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM PromoCodeEntity p WHERE LOWER(p.code) = LOWER(:code)")
    Optional<PromoCodeEntity> findByCodeIgnoreCaseForUpdate(@Param("code") String code);

    @Query("SELECT CASE WHEN COUNT(p) > 0 THEN true ELSE false END FROM PromoCodeEntity p WHERE LOWER(p.code) = LOWER(:code)")
    boolean existsByCodeIgnoreCase(@Param("code") String code);

    @Query("SELECT CASE WHEN COUNT(p) > 0 THEN true ELSE false END FROM PromoCodeEntity p WHERE LOWER(p.code) = LOWER(:code) AND p.id <> :excludeId")
    boolean existsByCodeIgnoreCaseAndIdNot(@Param("code") String code, @Param("excludeId") String excludeId);

    Optional<PromoCodeEntity> findFirstByIssuedToEmailIgnoreCaseOrderByCreatedAtDesc(String email);

    @Modifying(clearAutomatically = false, flushAutomatically = true)
    @Query("UPDATE PromoCodeEntity p SET p.usedCount = p.usedCount + 1, p.updatedAt = :now "
            + "WHERE p.id = :id AND (p.maxUses IS NULL OR p.usedCount < p.maxUses)")
    int incrementUsedCountAtomically(@Param("id") String id, @Param("now") Instant now);
}
