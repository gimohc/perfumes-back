package com.ruml.ecommerce.core.store.dao.jpa;

import com.ruml.ecommerce.core.store.entity.StoreEntity;
import com.ruml.ecommerce.core.store.identity.StoreId;
import com.ruml.ecommerce.core.store.port.StorePort;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class JpaStorePortAdapter implements StorePort {

    private final StoreRepository repository;

    public JpaStorePortAdapter(StoreRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<StoreEntity> findById(StoreId id) {
        return repository.findById(id);
    }

    @Override
    public StoreEntity save(StoreEntity store) {
        return repository.save(store);
    }
}
