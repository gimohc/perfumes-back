package com.ruml.ecommerce.core.order.usecase;

import com.ruml.ecommerce.core.order.entity.OrderEntity;
import com.ruml.ecommerce.core.order.entity.OrderItem;
import com.ruml.ecommerce.core.order.entity.readmodel.OrderReadModel;
import com.ruml.ecommerce.core.order.factory.request.SubmitOrderRequest;
import com.ruml.ecommerce.core.order.factory.response.OrderResponse;
import com.ruml.ecommerce.core.order.identity.OrderId;
import com.ruml.ecommerce.core.order.port.OrderPort;
import com.ruml.ecommerce.core.perfume.entity.PerfumeEntity;
import com.ruml.ecommerce.core.perfume.identity.PerfumeId;
import com.ruml.ecommerce.core.perfume.port.PerfumePort;
import com.ruml.ecommerce.core.shared.exception.DomainException;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContext;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContextHolder;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

public class DefaultSubmitOrderCommand implements SubmitOrderCommand {

    public static final String GUEST_PREFIX = "guest:";
    private static final BigDecimal TAX_RATE = BigDecimal.valueOf(0.15);

    private final OrderPort orderPort;
    private final PerfumePort perfumePort;

    public DefaultSubmitOrderCommand(OrderPort orderPort, PerfumePort perfumePort) {
        this.orderPort = orderPort;
        this.perfumePort = perfumePort;
    }

    @Override
    public OrderResponse execute(SubmitOrderRequest input) {
        if (input == null || input.items() == null || input.items().isEmpty()) {
            throw new DomainException("EMPTY_ORDER_ITEMS", "Order must contain at least one item");
        }

        List<OrderItem> items = input.items().stream()
                .map(req -> {
                    if (req == null || req.perfumeId() == null || req.perfumeId().isBlank()) {
                        throw new DomainException("INVALID_PERFUME_ID", "Perfume ID must not be blank");
                    }
                    PerfumeEntity perfume = perfumePort.findById(new PerfumeId(req.perfumeId()))
                            .orElseThrow(() -> new DomainException("PERFUME_NOT_FOUND", "Perfume not found: " + req.perfumeId()));
                    return new OrderItem(perfume.getId().value(), req.quantity(), perfume.getPrice());
                })
                .collect(Collectors.toList());

        String customerId = resolveCustomerId();

        OrderEntity order = new OrderEntity(
                new OrderId(UUID.randomUUID().toString()),
                customerId,
                items,
                TAX_RATE
        );

        orderPort.save(order);

        OrderReadModel readModel = new OrderReadModel(
                order.getId().value(),
                order.getCustomerId(),
                order.getStatus(),
                order.getItems(),
                order.getSubtotal(),
                order.getTax(),
                order.getTotal()
        );
        return new OrderResponse(readModel);
    }

    private String resolveCustomerId() {
        RequesterContext requester = RequesterContextHolder.getContext();
        if (requester != null && requester.userId() != null && !requester.userId().isBlank()) {
            return requester.userId();
        }
        return GUEST_PREFIX + UUID.randomUUID();
    }
}
