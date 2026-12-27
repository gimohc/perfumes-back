package com.ruml.ecommerce.core.storefront.dao;

import com.ruml.ecommerce.core.storefront.entity.BottleEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface BottleRepository extends JpaRepository<BottleEntity, String> {
    Page<BottleEntity> findByIsActiveTrue(Pageable pageable);
}
