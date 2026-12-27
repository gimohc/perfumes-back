package com.ruml.ecommerce.core.storefront.dao;

import com.ruml.ecommerce.core.storefront.entity.SavedRecipeEntity;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface SavedRecipeRepository extends JpaRepository<SavedRecipeEntity, String> {
    List<SavedRecipeEntity> findByUserIdOrderByCreatedAtDesc(String userId);
    Optional<SavedRecipeEntity> findByIdAndUserId(String id, String userId);
    void deleteByUserId(String userId);
}
