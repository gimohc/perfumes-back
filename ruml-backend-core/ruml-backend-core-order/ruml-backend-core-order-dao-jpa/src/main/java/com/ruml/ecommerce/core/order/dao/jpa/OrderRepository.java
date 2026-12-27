package com.ruml.ecommerce.core.order.dao.jpa;

import com.ruml.ecommerce.core.order.entity.OrderEntity;
import com.ruml.ecommerce.core.order.entity.OrderStatus;
import com.ruml.ecommerce.core.order.identity.OrderId;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface OrderRepository extends JpaRepository<OrderEntity, OrderId>, JpaSpecificationExecutor<OrderEntity> {
    List<OrderEntity> findByCustomerIdOrderByCreatedAtDesc(String customerId);

    @Query("SELECT o FROM OrderEntity o " +
           "WHERE (:status IS NULL OR o.status = :status) " +
           "AND (CAST(:search AS string) IS NULL OR LOWER(o.id.value) LIKE LOWER(CONCAT('%', CAST(:search AS string), '%')) " +
           "OR LOWER(o.customerId) LIKE LOWER(CONCAT('%', CAST(:search AS string), '%'))) " +
           "AND (:minAmount IS NULL OR o.total >= :minAmount) " +
           "AND (:maxAmount IS NULL OR o.total <= :maxAmount) " +
           "AND (:startDate IS NULL OR o.createdAt >= :startDate) " +
           "AND (:endDate IS NULL OR o.createdAt <= :endDate)")
    Page<OrderEntity> filterOrders(
            @Param("status") OrderStatus status,
            @Param("search") String search,
            @Param("minAmount") BigDecimal minAmount,
            @Param("maxAmount") BigDecimal maxAmount,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate,
            Pageable pageable);

    @Query("SELECT o FROM OrderEntity o " +
           "WHERE o.status IN :statuses " +
           "AND o.reservedUntil IS NOT NULL " +
           "AND o.reservedUntil < :cutoff")
    List<OrderEntity> findExpiredOrders(
            @Param("statuses") Collection<OrderStatus> statuses,
            @Param("cutoff") Instant cutoff);

    void deleteByCustomerId(String customerId);
}
