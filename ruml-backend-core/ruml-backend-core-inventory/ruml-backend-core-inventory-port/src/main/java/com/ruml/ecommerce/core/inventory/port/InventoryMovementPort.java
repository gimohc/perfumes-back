package com.ruml.ecommerce.core.inventory.port;

import com.ruml.ecommerce.core.inventory.entity.InventoryMovementEntity;
import com.ruml.ecommerce.core.inventory.entity.InventoryMovementType;
import java.util.List;

public interface InventoryMovementPort {
    InventoryMovementEntity save(InventoryMovementEntity movement);
    List<InventoryMovementEntity> findByOrderIdAndType(String orderId, InventoryMovementType type);
    List<InventoryMovementEntity> findByOrderId(String orderId);
    List<InventoryMovementEntity> findByVariantId(String variantId);
    boolean existsByOrderIdAndVariantIdAndType(String orderId, String variantId, InventoryMovementType type);
    boolean existsByOrderIdAndType(String orderId, InventoryMovementType type);
}
