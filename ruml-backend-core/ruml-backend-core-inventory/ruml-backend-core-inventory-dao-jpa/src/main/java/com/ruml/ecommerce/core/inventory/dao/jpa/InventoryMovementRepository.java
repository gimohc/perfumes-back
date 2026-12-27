package com.ruml.ecommerce.core.inventory.dao.jpa;

import com.ruml.ecommerce.core.inventory.entity.InventoryMovementEntity;
import com.ruml.ecommerce.core.inventory.entity.InventoryMovementType;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface InventoryMovementRepository extends JpaRepository<InventoryMovementEntity, String> {
    List<InventoryMovementEntity> findByOrderIdAndType(String orderId, InventoryMovementType type);
    List<InventoryMovementEntity> findByOrderId(String orderId);
    List<InventoryMovementEntity> findByVariantIdOrderByCreatedAtDesc(String variantId);
    boolean existsByOrderIdAndVariantIdAndType(String orderId, String variantId, InventoryMovementType type);
    boolean existsByOrderIdAndType(String orderId, InventoryMovementType type);
}
