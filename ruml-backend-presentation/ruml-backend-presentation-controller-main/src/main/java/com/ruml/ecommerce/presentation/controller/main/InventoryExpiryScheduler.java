package com.ruml.ecommerce.presentation.controller.main;

import com.ruml.ecommerce.core.inventory.usecase.InventoryService;
import com.ruml.ecommerce.core.order.dao.jpa.OrderRepository;
import com.ruml.ecommerce.core.order.entity.OrderEntity;
import com.ruml.ecommerce.core.order.entity.OrderStatus;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

@Component
public class InventoryExpiryScheduler {

    private static final Logger log = LoggerFactory.getLogger(InventoryExpiryScheduler.class);
    private static final List<OrderStatus> EXPIRABLE_STATUSES =
            List.of(OrderStatus.PENDING_PAYMENT, OrderStatus.PENDING);

    private final OrderRepository orderRepository;
    private final InventoryService inventoryService;
    private final TransactionTemplate transactionTemplate;

    public InventoryExpiryScheduler(
            OrderRepository orderRepository,
            InventoryService inventoryService,
            TransactionTemplate transactionTemplate) {
        this.orderRepository = orderRepository;
        this.inventoryService = inventoryService;
        this.transactionTemplate = transactionTemplate;
    }

    @Scheduled(fixedDelay = 300_000)
    public int releaseExpiredOrders() {
        Instant now = Instant.now();
        List<OrderEntity> expired = orderRepository.findExpiredOrders(EXPIRABLE_STATUSES, now);
        if (expired.isEmpty()) {
            return 0;
        }

        int cancelledCount = 0;
        for (OrderEntity candidate : expired) {
            Boolean cancelled = transactionTemplate.execute(status -> {
                OrderEntity order = orderRepository.findById(candidate.getId()).orElse(null);
                if (order == null
                        || !EXPIRABLE_STATUSES.contains(order.getStatus())
                        || order.getReservedUntil() == null
                        || !order.getReservedUntil().isBefore(now)) {
                    return Boolean.FALSE;
                }
                order.updateStatus(OrderStatus.CANCELLED);
                orderRepository.save(order);
                inventoryService.releaseForOrder(
                        order.getId().value(),
                        "RESERVATION_EXPIRED",
                        "system:expiry-scheduler");
                return Boolean.TRUE;
            });
            if (Boolean.TRUE.equals(cancelled)) {
                cancelledCount++;
            }
        }

        if (cancelledCount > 0) {
            log.info("Expired {} unpaid orders and released reserved inventory", cancelledCount);
        }
        return cancelledCount;
    }
}
