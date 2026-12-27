package com.ruml.ecommerce.core.storefront.dao;

import com.ruml.ecommerce.core.storefront.entity.CarFreshenerEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface CarFreshenerRepository extends JpaRepository<CarFreshenerEntity, String> {
    Page<CarFreshenerEntity> findByIsActiveTrue(Pageable pageable);
}
