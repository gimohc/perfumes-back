package com.ruml.ecommerce.core.support.dao.jpa;

import com.ruml.ecommerce.core.shared.dao.pagination.PaginationMapper;
import com.ruml.ecommerce.core.shared.entity.pagination.PageQuery;
import com.ruml.ecommerce.core.shared.entity.pagination.PageResult;
import com.ruml.ecommerce.core.support.entity.ContactMessageEntity;
import com.ruml.ecommerce.core.support.entity.readmodel.ContactMessageReadModel;
import com.ruml.ecommerce.core.support.port.SupportReadPort;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

@Repository
public class JpaSupportReadPortAdapter implements SupportReadPort {

    private final SupportRepository repository;

    public JpaSupportReadPortAdapter(SupportRepository repository) {
        this.repository = repository;
    }

    @Override
    public PageResult<ContactMessageReadModel> findMessages(PageQuery query) {
        Pageable pageable = PaginationMapper.toPageable(query, PaginationMapper.MESSAGE_SORT_FIELDS);
        Page<ContactMessageEntity> page = repository.findAll(pageable);
        return PaginationMapper.toPageResult(page, JpaSupportReadPortAdapter::toReadModel);
    }

    private static ContactMessageReadModel toReadModel(ContactMessageEntity entity) {
        return new ContactMessageReadModel(
                entity.getId().value(),
                entity.getSenderEmail(),
                entity.getSubject(),
                entity.getMessageBody(),
                entity.isReplied(),
                entity.getName(),
                entity.getPhone(),
                entity.getReplyBody(),
                entity.getRepliedAt(),
                entity.getCreatedAt()
        );
    }
}
