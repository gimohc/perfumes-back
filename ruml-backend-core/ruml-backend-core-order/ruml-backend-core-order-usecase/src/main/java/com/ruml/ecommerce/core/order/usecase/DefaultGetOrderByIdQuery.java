package com.ruml.ecommerce.core.order.usecase;

import com.ruml.ecommerce.core.order.entity.readmodel.OrderReadModel;
import com.ruml.ecommerce.core.order.factory.request.GetOrderByIdRequest;
import com.ruml.ecommerce.core.order.factory.response.OrderResponse;
import com.ruml.ecommerce.core.order.identity.OrderId;
import com.ruml.ecommerce.core.order.port.OrderReadPort;
import com.ruml.ecommerce.core.shared.exception.DomainException;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContext;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContextHolder;

public class DefaultGetOrderByIdQuery implements GetOrderByIdQuery {

    private final OrderReadPort orderReadPort;

    public DefaultGetOrderByIdQuery(OrderReadPort orderReadPort) {
        this.orderReadPort = orderReadPort;
    }

    @Override
    public OrderResponse execute(GetOrderByIdRequest input) {
        if (input == null || input.orderId() == null || input.orderId().isBlank()) {
            throw new DomainException("INVALID_ORDER_ID", "Order ID must not be blank");
        }
        RequesterContext requester = RequesterContextHolder.getContext();
        if (requester == null || requester.userId() == null || requester.userId().isBlank()) {
            throw new DomainException("UNAUTHORIZED", "Authentication is required to access this order");
        }

        OrderReadModel order = orderReadPort.findById(new OrderId(input.orderId()))
                .orElseThrow(() -> new DomainException("ORDER_NOT_FOUND", "Order not found"));

        boolean isOwner = order.customerId() != null
                && !order.customerId().startsWith(DefaultSubmitOrderCommand.GUEST_PREFIX)
                && order.customerId().equals(requester.userId());

        if (!isOwner && !requester.isAdmin()) {
            throw new DomainException("FORBIDDEN", "You do not have permission to access this order");
        }

        return new OrderResponse(order);
    }
}
