package com.ruml.ecommerce.core.storefront.dao;

import com.ruml.ecommerce.core.storefront.entity.CartEntity;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface CartRepository extends JpaRepository<CartEntity, String> {
    Optional<CartEntity> findByUserId(String userId);
    void deleteByUserId(String userId);
}
