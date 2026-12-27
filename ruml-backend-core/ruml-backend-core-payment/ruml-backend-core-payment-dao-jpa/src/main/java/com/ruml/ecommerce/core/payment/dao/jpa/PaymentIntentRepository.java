package com.ruml.ecommerce.core.payment.dao.jpa;

import com.ruml.ecommerce.core.payment.entity.PaymentIntentEntity;
import com.ruml.ecommerce.core.payment.entity.PaymentIntentId;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface PaymentIntentRepository extends JpaRepository<PaymentIntentEntity, PaymentIntentId> {
    Optional<PaymentIntentEntity> findByIdempotencyKey(String idempotencyKey);
    Optional<PaymentIntentEntity> findFirstByOrderIdOrderByCreatedAtDesc(String orderId);
}
