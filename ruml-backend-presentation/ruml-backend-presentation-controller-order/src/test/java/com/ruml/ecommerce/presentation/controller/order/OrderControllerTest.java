package com.ruml.ecommerce.presentation.controller.order;

import com.ruml.ecommerce.core.order.entity.OrderStatus;
import com.ruml.ecommerce.core.order.entity.readmodel.OrderReadModel;
import com.ruml.ecommerce.core.order.factory.request.GetOrderByIdRequest;
import com.ruml.ecommerce.core.order.factory.request.SubmitOrderRequest;
import com.ruml.ecommerce.core.order.factory.request.SubmitOrderRequest.CartItemRequest;
import com.ruml.ecommerce.core.order.factory.response.OrderResponse;
import com.ruml.ecommerce.core.order.usecase.GetOrderByIdQuery;
import com.ruml.ecommerce.core.order.usecase.ListOrdersQuery;
import com.ruml.ecommerce.core.order.usecase.SubmitOrderCommand;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContext;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContextHolder;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderControllerTest {

    @Mock
    private SubmitOrderCommand submitOrderCommand;

    @Mock
    private ListOrdersQuery listOrdersQuery;

    @Mock
    private GetOrderByIdQuery getOrderByIdQuery;

    @AfterEach
    void tearDown() {
        RequesterContextHolder.clearContext();
    }

    @Test
    void listAdminOrdersHasPreAuthorizeAnnotation() throws Exception {
        Method method = OrderController.class.getMethod("listOrders", int.class, int.class, String.class, String.class);
        PreAuthorize preAuthorize = method.getAnnotation(PreAuthorize.class);
        assertNotNull(preAuthorize);
        assertEquals("hasAnyRole('ADMIN', 'SUPER_ADMIN')", preAuthorize.value());
    }

    @Test
    void submitOrderIgnoresTamperedCustomerIdAndRejectsEmptyItems() {
        OrderController controller = new OrderController(submitOrderCommand, listOrdersQuery, getOrderByIdQuery);

        ResponseEntity<OrderResponse> bad = controller.submitOrder(new SubmitOrderRequest("c-1", List.of()));
        assertEquals(HttpStatus.BAD_REQUEST, bad.getStatusCode());
        verifyNoInteractions(submitOrderCommand);

        RequesterContextHolder.setContext(new RequesterContext("buyer-a", Set.of("ROLE_CUSTOMER"), Locale.ENGLISH));
        when(submitOrderCommand.execute(any())).thenReturn(new OrderResponse(null));

        controller.submitOrder(new SubmitOrderRequest("victim-b", List.of(new CartItemRequest("p-1", 1))));
        ArgumentCaptor<SubmitOrderRequest> captor = ArgumentCaptor.forClass(SubmitOrderRequest.class);
        verify(submitOrderCommand).execute(captor.capture());
        assertEquals("buyer-a", captor.getValue().customerId());

        RequesterContextHolder.clearContext();
        controller.submitOrder(new SubmitOrderRequest("victim-b", List.of(new CartItemRequest("p-1", 1))));
        verify(submitOrderCommand, org.mockito.Mockito.times(2)).execute(captor.capture());
        String guestCustomerId = captor.getValue().customerId();
        assertNull(guestCustomerId);
    }

    @Test
    void getOrderByIdEnforcesBolaOwnership() {
        OrderController controller = new OrderController(submitOrderCommand, listOrdersQuery, getOrderByIdQuery);
        OrderReadModel buyerBOrder = new OrderReadModel(
                "order-99", "buyer-b", OrderStatus.PENDING, List.of(),
                BigDecimal.TEN, BigDecimal.ONE, new BigDecimal("11"));
        when(getOrderByIdQuery.execute(new GetOrderByIdRequest("order-99")))
                .thenReturn(new OrderResponse(buyerBOrder));

        assertEquals(HttpStatus.UNAUTHORIZED, controller.getOrderById("order-99").getStatusCode());

        RequesterContextHolder.setContext(new RequesterContext("buyer-a", Set.of("ROLE_CUSTOMER"), Locale.ENGLISH));
        assertEquals(HttpStatus.FORBIDDEN, controller.getOrderById("order-99").getStatusCode());

        RequesterContextHolder.setContext(new RequesterContext("buyer-b", Set.of("ROLE_CUSTOMER"), Locale.ENGLISH));
        assertEquals(HttpStatus.OK, controller.getOrderById("order-99").getStatusCode());

        RequesterContextHolder.setContext(new RequesterContext("super-1", Set.of("ROLE_SUPER_ADMIN"), Locale.ENGLISH));
        assertEquals(HttpStatus.OK, controller.getOrderById("order-99").getStatusCode());

        OrderReadModel guestOrder = new OrderReadModel(
                "order-guest", null, OrderStatus.PENDING_PAYMENT, List.of(),
                BigDecimal.TEN, BigDecimal.ONE, new BigDecimal("11"));
        when(getOrderByIdQuery.execute(new GetOrderByIdRequest("order-guest")))
                .thenReturn(new OrderResponse(guestOrder));

        RequesterContextHolder.clearContext();
        assertEquals(HttpStatus.UNAUTHORIZED, controller.getOrderById("order-guest").getStatusCode());

        RequesterContextHolder.setContext(new RequesterContext("buyer-a", Set.of("ROLE_CUSTOMER"), Locale.ENGLISH));
        assertEquals(HttpStatus.FORBIDDEN, controller.getOrderById("order-guest").getStatusCode());

        RequesterContextHolder.setContext(new RequesterContext("admin-1", Set.of("ROLE_ADMIN"), Locale.ENGLISH));
        assertEquals(HttpStatus.OK, controller.getOrderById("order-guest").getStatusCode());
    }
}
