package com.ruml.ecommerce.core.order.dao.jpa;

import com.ruml.ecommerce.core.order.entity.OrderEntity;
import com.ruml.ecommerce.core.order.entity.readmodel.OrderReadModel;
import com.ruml.ecommerce.core.order.identity.OrderId;
import com.ruml.ecommerce.core.order.port.OrderReadPort;
import com.ruml.ecommerce.core.shared.dao.pagination.PaginationMapper;
import com.ruml.ecommerce.core.shared.entity.pagination.PageQuery;
import com.ruml.ecommerce.core.shared.entity.pagination.PageResult;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

@Repository
public class JpaOrderReadPortAdapter implements OrderReadPort {

    private final OrderRepository repository;

    public JpaOrderReadPortAdapter(OrderRepository repository) {
        this.repository = repository;
    }

    @Override
    public PageResult<OrderReadModel> findOrders(PageQuery query) {
        Pageable pageable = PaginationMapper.toPageable(query, PaginationMapper.ORDER_SORT_FIELDS);
        Page<OrderEntity> page = repository.findAll(pageable);
        return PaginationMapper.toPageResult(page, JpaOrderReadPortAdapter::toReadModel);
    }

    @Override
    public Optional<OrderReadModel> findById(OrderId id) {
        return repository.findById(id).map(JpaOrderReadPortAdapter::toReadModel);
    }

    private static OrderReadModel toReadModel(OrderEntity entity) {
        return new OrderReadModel(
                entity.getId().value(),
                entity.getCustomerId(),
                entity.getStatus(),
                entity.getItems(),
                entity.getSubtotal(),
                entity.getTax(),
                entity.getTotal(),
                entity.getCurrency(),
                entity.getDiscountAmount(),
                entity.getShippingFee(),
                entity.getCountry(),
                entity.getGovernorate(),
                entity.getCity(),
                entity.getStreetAddress(),
                entity.getCustomerName(),
                entity.getCustomerEmail(),
                entity.getCustomerPhone(),
                entity.getCarrier(),
                entity.getTrackingNumber(),
                entity.getPaymentMethod(),
                entity.getCliqSenderRef(),
                entity.getRefundedAmount(),
                entity.getRefundReason(),
                entity.getRefundReference()
        );
    }
}
