package com.ruml.ecommerce.core.b2b.dao.jpa;

import com.ruml.ecommerce.core.b2b.entity.B2BQuoteEntity;
import com.ruml.ecommerce.core.b2b.entity.B2BQuoteId;
import com.ruml.ecommerce.core.b2b.entity.readmodel.QuoteReadModel;
import com.ruml.ecommerce.core.b2b.port.QuoteReadPort;
import com.ruml.ecommerce.core.shared.dao.pagination.PaginationMapper;
import com.ruml.ecommerce.core.shared.entity.pagination.PageQuery;
import com.ruml.ecommerce.core.shared.entity.pagination.PageResult;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

@Repository
public class JpaQuoteReadPortAdapter implements QuoteReadPort {

    private final B2BQuoteRepository repository;

    public JpaQuoteReadPortAdapter(B2BQuoteRepository repository) {
        this.repository = repository;
    }

    @Override
    public PageResult<QuoteReadModel> findInvoices(PageQuery query) {
        Pageable pageable = PaginationMapper.toPageable(query, PaginationMapper.INVOICE_SORT_FIELDS);
        Page<B2BQuoteEntity> page = repository.findAll(pageable);
        return PaginationMapper.toPageResult(page, JpaQuoteReadPortAdapter::toReadModel);
    }

    @Override
    public Optional<QuoteReadModel> findById(B2BQuoteId id) {
        return repository.findById(id).map(JpaQuoteReadPortAdapter::toReadModel);
    }

    private static QuoteReadModel toReadModel(B2BQuoteEntity entity) {
        return new QuoteReadModel(
                entity.getId().value(),
                entity.getCustomerEmail(),
                entity.getCompanyName(),
                entity.getStatus(),
                entity.getItems(),
                entity.getTerms()
        );
    }
}
