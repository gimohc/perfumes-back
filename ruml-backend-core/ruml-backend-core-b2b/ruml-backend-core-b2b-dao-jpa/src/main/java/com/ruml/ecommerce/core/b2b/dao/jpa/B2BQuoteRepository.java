package com.ruml.ecommerce.core.b2b.dao.jpa;

import com.ruml.ecommerce.core.b2b.entity.B2BQuoteEntity;
import com.ruml.ecommerce.core.b2b.entity.B2BQuoteId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface B2BQuoteRepository extends JpaRepository<B2BQuoteEntity, B2BQuoteId> {
}
