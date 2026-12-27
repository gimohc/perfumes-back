package com.ruml.ecommerce.core.order.dao.jpa;

import com.ruml.ecommerce.core.order.entity.OrderEntity;
import com.ruml.ecommerce.core.order.identity.OrderId;
import com.ruml.ecommerce.core.order.port.OrderPort;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class JpaOrderPortAdapter implements OrderPort {

    private final OrderRepository repository;

    public JpaOrderPortAdapter(OrderRepository repository) {
        this.repository = repository;
    }

    @Override
    public void save(OrderEntity order) {
        repository.save(order);
    }

    @Override
    public void saveAndFlush(OrderEntity order) {
        repository.saveAndFlush(order);
    }

    @Override
    public Optional<OrderEntity> findById(OrderId id) {
        return repository.findById(id);
    }
}
