package com.ruml.ecommerce.core.storefront.dao;

import com.ruml.ecommerce.core.storefront.entity.PromoRedemptionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface PromoRedemptionRepository extends JpaRepository<PromoRedemptionEntity, String> {

    @Query("SELECT COUNT(r) FROM PromoRedemptionEntity r WHERE r.promoId = :promoId AND ("
            + "(:userId IS NOT NULL AND r.userId = :userId) OR "
            + "(:email IS NOT NULL AND LOWER(r.email) = LOWER(:email)))")
    long countByPromoIdAndUserIdOrEmailIgnoreCase(
            @Param("promoId") String promoId,
            @Param("userId") String userId,
            @Param("email") String email);

    boolean existsByPromoIdAndOrderId(String promoId, String orderId);
}
