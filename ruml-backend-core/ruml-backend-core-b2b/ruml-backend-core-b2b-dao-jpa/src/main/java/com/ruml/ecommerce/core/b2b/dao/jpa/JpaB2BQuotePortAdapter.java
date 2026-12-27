package com.ruml.ecommerce.core.b2b.dao.jpa;

import com.ruml.ecommerce.core.b2b.entity.B2BQuoteEntity;
import com.ruml.ecommerce.core.b2b.entity.B2BQuoteId;
import com.ruml.ecommerce.core.b2b.port.B2BQuotePort;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class JpaB2BQuotePortAdapter implements B2BQuotePort {

    private final B2BQuoteRepository repository;

    public JpaB2BQuotePortAdapter(B2BQuoteRepository repository) {
        this.repository = repository;
    }

    @Override
    public B2BQuoteEntity save(B2BQuoteEntity quote) {
        return repository.save(quote);
    }

    @Override
    public Optional<B2BQuoteEntity> findById(B2BQuoteId id) {
        return repository.findById(id);
    }
}
