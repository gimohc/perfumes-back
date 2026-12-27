package com.ruml.ecommerce.core.inventory.dao.jpa;

import com.ruml.ecommerce.core.inventory.entity.InventoryItemEntity;
import com.ruml.ecommerce.core.inventory.entity.InventoryItemId;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface InventoryRepository extends JpaRepository<InventoryItemEntity, InventoryItemId> {
    Optional<InventoryItemEntity> findByPerfumeId(String perfumeId);
}
