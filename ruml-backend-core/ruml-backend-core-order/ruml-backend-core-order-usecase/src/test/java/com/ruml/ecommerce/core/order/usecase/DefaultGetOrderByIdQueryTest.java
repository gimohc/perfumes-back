package com.ruml.ecommerce.core.order.usecase;

import com.ruml.ecommerce.core.order.entity.OrderStatus;
import com.ruml.ecommerce.core.order.entity.readmodel.OrderReadModel;
import com.ruml.ecommerce.core.order.factory.request.GetOrderByIdRequest;
import com.ruml.ecommerce.core.order.factory.response.OrderResponse;
import com.ruml.ecommerce.core.order.identity.OrderId;
import com.ruml.ecommerce.core.order.port.OrderReadPort;
import com.ruml.ecommerce.core.shared.exception.DomainException;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContext;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContextHolder;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DefaultGetOrderByIdQueryTest {

    @Mock
    private OrderReadPort orderReadPort;

    @AfterEach
    void tearDown() {
        RequesterContextHolder.clearContext();
    }

    @Test
    void allowsOwnerAndAdminAndDeniesOtherBuyer() {
        OrderId orderId = new OrderId("order-1");
        OrderReadModel buyerBOrder = new OrderReadModel(
                "order-1", "buyer-b", OrderStatus.PENDING, List.of(),
                BigDecimal.TEN, BigDecimal.ONE, new BigDecimal("11"));
        when(orderReadPort.findById(orderId)).thenReturn(Optional.of(buyerBOrder));

        DefaultGetOrderByIdQuery query = new DefaultGetOrderByIdQuery(orderReadPort);

        RequesterContextHolder.setContext(new RequesterContext("buyer-b", Set.of("ROLE_CUSTOMER"), Locale.ENGLISH));
        OrderResponse ownerResponse = query.execute(new GetOrderByIdRequest("order-1"));
        assertEquals("order-1", ownerResponse.order().orderId());

        RequesterContextHolder.setContext(new RequesterContext("admin-1", Set.of("ROLE_ADMIN"), Locale.ENGLISH));
        OrderResponse adminResponse = query.execute(new GetOrderByIdRequest("order-1"));
        assertEquals("order-1", adminResponse.order().orderId());

        RequesterContextHolder.setContext(new RequesterContext("buyer-a", Set.of("ROLE_CUSTOMER"), Locale.ENGLISH));
        DomainException forbidden = assertThrows(DomainException.class,
                () -> query.execute(new GetOrderByIdRequest("order-1")));
        assertEquals("FORBIDDEN", forbidden.getCode());
    }

    @Test
    void rejectsMissingOrderAndUnauthenticatedCaller() {
        DefaultGetOrderByIdQuery query = new DefaultGetOrderByIdQuery(orderReadPort);

        DomainException unauth = assertThrows(DomainException.class,
                () -> query.execute(new GetOrderByIdRequest("order-1")));
        assertEquals("UNAUTHORIZED", unauth.getCode());

        RequesterContextHolder.setContext(new RequesterContext("buyer-a", Set.of("ROLE_CUSTOMER"), Locale.ENGLISH));
        when(orderReadPort.findById(new OrderId("missing"))).thenReturn(Optional.empty());
        DomainException notFound = assertThrows(DomainException.class,
                () -> query.execute(new GetOrderByIdRequest("missing")));
        assertEquals("ORDER_NOT_FOUND", notFound.getCode());
    }

    @Test
    void deniesCustomerAccessToGuestOrder() {
        OrderId orderId = new OrderId("guest-order-1");
        OrderReadModel guestOrder = new OrderReadModel(
                "guest-order-1", "guest:1234", OrderStatus.PENDING, List.of(),
                BigDecimal.TEN, BigDecimal.ONE, new BigDecimal("11"));
        when(orderReadPort.findById(orderId)).thenReturn(Optional.of(guestOrder));

        RequesterContextHolder.setContext(new RequesterContext("guest:1234", Set.of("ROLE_CUSTOMER"), Locale.ENGLISH));
        DefaultGetOrderByIdQuery query = new DefaultGetOrderByIdQuery(orderReadPort);
        DomainException forbidden = assertThrows(DomainException.class,
                () -> query.execute(new GetOrderByIdRequest("guest-order-1")));
        assertEquals("FORBIDDEN", forbidden.getCode());

        OrderId nullGuestId = new OrderId("guest-order-null");
        OrderReadModel nullGuestOrder = new OrderReadModel(
                "guest-order-null", null, OrderStatus.PENDING_PAYMENT, List.of(),
                BigDecimal.TEN, BigDecimal.ONE, new BigDecimal("11"));
        when(orderReadPort.findById(nullGuestId)).thenReturn(Optional.of(nullGuestOrder));

        RequesterContextHolder.setContext(new RequesterContext("buyer-a", Set.of("ROLE_CUSTOMER"), Locale.ENGLISH));
        DomainException forbiddenNull = assertThrows(DomainException.class,
                () -> query.execute(new GetOrderByIdRequest("guest-order-null")));
        assertEquals("FORBIDDEN", forbiddenNull.getCode());

        RequesterContextHolder.setContext(new RequesterContext("admin-1", Set.of("ROLE_ADMIN"), Locale.ENGLISH));
        assertEquals("guest-order-null", query.execute(new GetOrderByIdRequest("guest-order-null")).order().orderId());
    }
}
