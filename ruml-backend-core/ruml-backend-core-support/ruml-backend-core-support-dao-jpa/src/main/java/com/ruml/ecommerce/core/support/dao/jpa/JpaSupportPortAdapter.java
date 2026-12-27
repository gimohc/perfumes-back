package com.ruml.ecommerce.core.support.dao.jpa;

import com.ruml.ecommerce.core.support.entity.ContactMessageEntity;
import com.ruml.ecommerce.core.support.identity.SupportId;
import com.ruml.ecommerce.core.support.port.SupportPort;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class JpaSupportPortAdapter implements SupportPort {

    private final SupportRepository repository;

    public JpaSupportPortAdapter(SupportRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<ContactMessageEntity> findById(SupportId id) {
        return repository.findById(id);
    }

    @Override
    public ContactMessageEntity save(ContactMessageEntity message) {
        return repository.save(message);
    }
}
