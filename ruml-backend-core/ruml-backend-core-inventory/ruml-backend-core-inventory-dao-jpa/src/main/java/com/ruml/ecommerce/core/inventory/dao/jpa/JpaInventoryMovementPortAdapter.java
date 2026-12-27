package com.ruml.ecommerce.core.inventory.dao.jpa;

import com.ruml.ecommerce.core.inventory.entity.InventoryMovementEntity;
import com.ruml.ecommerce.core.inventory.entity.InventoryMovementType;
import com.ruml.ecommerce.core.inventory.port.InventoryMovementPort;
import java.util.List;
import org.springframework.stereotype.Repository;

@Repository
public class JpaInventoryMovementPortAdapter implements InventoryMovementPort {

    private final InventoryMovementRepository repository;

    public JpaInventoryMovementPortAdapter(InventoryMovementRepository repository) {
        this.repository = repository;
    }

    @Override
    public InventoryMovementEntity save(InventoryMovementEntity movement) {
        return repository.save(movement);
    }

    @Override
    public List<InventoryMovementEntity> findByOrderIdAndType(String orderId, InventoryMovementType type) {
        return repository.findByOrderIdAndType(orderId, type);
    }

    @Override
    public List<InventoryMovementEntity> findByOrderId(String orderId) {
        return repository.findByOrderId(orderId);
    }

    @Override
    public List<InventoryMovementEntity> findByVariantId(String variantId) {
        return repository.findByVariantIdOrderByCreatedAtDesc(variantId);
    }

    @Override
    public boolean existsByOrderIdAndVariantIdAndType(String orderId, String variantId, InventoryMovementType type) {
        return repository.existsByOrderIdAndVariantIdAndType(orderId, variantId, type);
    }

    @Override
    public boolean existsByOrderIdAndType(String orderId, InventoryMovementType type) {
        return repository.existsByOrderIdAndType(orderId, type);
    }
}
