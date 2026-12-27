package com.ruml.ecommerce.core.payment.dao.jpa;

import com.ruml.ecommerce.core.payment.entity.PaymentIntentEntity;
import com.ruml.ecommerce.core.payment.entity.PaymentIntentId;
import com.ruml.ecommerce.core.payment.port.PaymentIntentPort;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class JpaPaymentIntentPortAdapter implements PaymentIntentPort {

    private final PaymentIntentRepository repository;

    public JpaPaymentIntentPortAdapter(PaymentIntentRepository repository) {
        this.repository = repository;
    }

    @Override
    public PaymentIntentEntity save(PaymentIntentEntity entity) {
        return repository.save(entity);
    }

    @Override
    public Optional<PaymentIntentEntity> findById(PaymentIntentId id) {
        return repository.findById(id);
    }

    @Override
    public Optional<PaymentIntentEntity> findByIdempotencyKey(String idempotencyKey) {
        return repository.findByIdempotencyKey(idempotencyKey);
    }

    @Override
    public Optional<PaymentIntentEntity> findFirstByOrderIdOrderByCreatedAtDesc(String orderId) {
        return repository.findFirstByOrderIdOrderByCreatedAtDesc(orderId);
    }
}
