package com.ruml.ecommerce.core.support.dao.inmemory;

import com.ruml.ecommerce.core.support.dao.SupportDao;
import com.ruml.ecommerce.core.support.entity.ContactMessageEntity;
import com.ruml.ecommerce.core.support.identity.SupportId;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Map;

public class InMemorySupportDao implements SupportDao {
    private final Map<SupportId, ContactMessageEntity> store = new ConcurrentHashMap<>();

    @Override
    public Optional<ContactMessageEntity> findById(SupportId id) {
        return Optional.ofNullable(store.get(id));
    }
    
    public ContactMessageEntity save(ContactMessageEntity entity) {
        store.put(entity.getId(), entity);
        return entity;
    }
}
