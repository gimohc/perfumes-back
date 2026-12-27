package com.ruml.ecommerce.core.storefront.dao;

import com.ruml.ecommerce.core.storefront.entity.OfferItemEntity;
import com.ruml.ecommerce.core.storefront.entity.OfferItemId;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface OfferItemRepository extends JpaRepository<OfferItemEntity, OfferItemId> {
    List<OfferItemEntity> findByOfferId(String offerId);
}
