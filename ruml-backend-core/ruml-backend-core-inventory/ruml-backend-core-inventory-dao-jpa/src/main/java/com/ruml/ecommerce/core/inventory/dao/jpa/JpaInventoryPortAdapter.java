package com.ruml.ecommerce.core.inventory.dao.jpa;

import com.ruml.ecommerce.core.inventory.entity.InventoryItemEntity;
import com.ruml.ecommerce.core.inventory.entity.InventoryItemId;
import com.ruml.ecommerce.core.inventory.port.InventoryPort;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class JpaInventoryPortAdapter implements InventoryPort {

    private final InventoryRepository repository;

    public JpaInventoryPortAdapter(InventoryRepository repository) {
        this.repository = repository;
    }

    @Override
    public InventoryItemEntity save(InventoryItemEntity item) {
        return repository.save(item);
    }

    @Override
    public Optional<InventoryItemEntity> findById(InventoryItemId id) {
        return repository.findById(id);
    }

    @Override
    public Optional<InventoryItemEntity> findByPerfumeId(String perfumeId) {
        return repository.findByPerfumeId(perfumeId);
    }
}
