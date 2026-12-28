package com.ruml.ecommerce.core.order.dao.jpa;

import com.ruml.ecommerce.core.order.entity.OrderEntity;
import com.ruml.ecommerce.core.order.entity.OrderStatus;
import com.ruml.ecommerce.core.order.identity.OrderId;
import jakarta.persistence.criteria.Predicate;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface OrderRepository extends JpaRepository<OrderEntity, OrderId>, JpaSpecificationExecutor<OrderEntity> {
    List<OrderEntity> findByCustomerIdOrderByCreatedAtDesc(String customerId);

    default Page<OrderEntity> filterOrders(
            OrderStatus status,
            String search,
            BigDecimal minAmount,
            BigDecimal maxAmount,
            Instant startDate,
            Instant endDate,
            Pageable pageable) {
        Specification<OrderEntity> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("id").get("value")), pattern),
                        cb.like(cb.lower(root.get("customerId")), pattern)));
            }
            if (minAmount != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("total"), minAmount));
            }
            if (maxAmount != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("total"), maxAmount));
            }
            if (startDate != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), startDate));
            }
            if (endDate != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("createdAt"), endDate));
            }
            return predicates.isEmpty() ? cb.conjunction() : cb.and(predicates.toArray(Predicate[]::new));
        };
        return findAll(spec, pageable);
    }

    @Query("SELECT o FROM OrderEntity o " +
           "WHERE o.status IN :statuses " +
           "AND o.reservedUntil IS NOT NULL " +
           "AND o.reservedUntil < :cutoff")
    List<OrderEntity> findExpiredOrders(
            @Param("statuses") Collection<OrderStatus> statuses,
            @Param("cutoff") Instant cutoff);

    void deleteByCustomerId(String customerId);
}
