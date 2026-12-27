package com.ruml.ecommerce.presentation.controller.order;

import org.springframework.web.bind.annotation.RestController;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.web.bind.annotation.RequestMapping;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;

import com.ruml.ecommerce.core.order.entity.readmodel.OrderReadModel;
import com.ruml.ecommerce.core.order.factory.request.GetOrderByIdRequest;
import com.ruml.ecommerce.core.order.factory.request.SubmitOrderRequest;
import com.ruml.ecommerce.core.order.factory.request.ListOrdersRequest;
import com.ruml.ecommerce.core.order.factory.response.OrderResponse;
import com.ruml.ecommerce.core.order.factory.response.ListOrdersResponse;
import com.ruml.ecommerce.core.order.usecase.DefaultSubmitOrderCommand;
import com.ruml.ecommerce.core.order.usecase.GetOrderByIdQuery;
import com.ruml.ecommerce.core.order.usecase.SubmitOrderCommand;
import com.ruml.ecommerce.core.order.usecase.ListOrdersQuery;
import com.ruml.ecommerce.core.shared.entity.pagination.PageQuery;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContext;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContextHolder;

import jakarta.validation.Valid;
import java.util.UUID;

@RestController
@Tag(name = "Order", description = "Order management API")
@RequestMapping("/api/orders")
public class OrderController {

    private final SubmitOrderCommand submitOrderCommand;
    private final ListOrdersQuery listOrdersQuery;
    private final GetOrderByIdQuery getOrderByIdQuery;

    public OrderController(
            SubmitOrderCommand submitOrderCommand,
            ListOrdersQuery listOrdersQuery,
            GetOrderByIdQuery getOrderByIdQuery) {
        this.submitOrderCommand = submitOrderCommand;
        this.listOrdersQuery = listOrdersQuery;
        this.getOrderByIdQuery = getOrderByIdQuery;
    }

    @PostMapping
    @Operation(summary = "Submit a new order")
    public ResponseEntity<OrderResponse> submitOrder(@Valid @RequestBody SubmitOrderRequest request) {
        if (request == null || request.items() == null || request.items().isEmpty()) {
            return ResponseEntity.badRequest().build();
        }
        RequesterContext requester = RequesterContextHolder.getContext();
        String resolvedCustomerId = (requester != null && requester.userId() != null && !requester.userId().isBlank())
                ? requester.userId()
                : DefaultSubmitOrderCommand.GUEST_PREFIX + UUID.randomUUID();
        SubmitOrderRequest sanitizedRequest = new SubmitOrderRequest(
                resolvedCustomerId,
                request.items(),
                request.country(),
                request.governorate(),
                request.city(),
                request.streetAddress(),
                request.customerName(),
                request.customerEmail(),
                request.customerPhone(),
                request.promoCode(),
                request.displayCurrency());
        OrderResponse response = submitOrderCommand.execute(sanitizedRequest);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get order by ID")
    public ResponseEntity<OrderResponse> getOrderById(@PathVariable String id) {
        if (id == null || id.isBlank()) {
            return ResponseEntity.badRequest().build();
        }
        RequesterContext requester = RequesterContextHolder.getContext();
        if (requester == null || requester.userId() == null || requester.userId().isBlank()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        OrderResponse response = getOrderByIdQuery.execute(new GetOrderByIdRequest(id));
        if (response == null || response.order() == null) {
            return ResponseEntity.notFound().build();
        }
        OrderReadModel order = response.order();
        boolean isOwner = order.customerId() != null
                && !order.customerId().startsWith(DefaultSubmitOrderCommand.GUEST_PREFIX)
                && order.customerId().equals(requester.userId());
        if (!isOwner && !requester.isAdmin()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        return ResponseEntity.ok(response);
    }

    @GetMapping("/admin")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @Operation(summary = "List all orders (Admin only)")
    public ResponseEntity<ListOrdersResponse> listOrders(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDirection) {
        
        PageQuery query = new PageQuery(page, size, sortBy, sortDirection);
        ListOrdersResponse response = listOrdersQuery.execute(new ListOrdersRequest(query));
        return ResponseEntity.ok(response);
    }
}
