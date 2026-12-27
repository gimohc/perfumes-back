package com.ruml.ecommerce.core.order.usecase;

import com.ruml.ecommerce.core.order.entity.OrderEntity;
import com.ruml.ecommerce.core.order.factory.request.SubmitOrderRequest;
import com.ruml.ecommerce.core.order.factory.request.SubmitOrderRequest.CartItemRequest;
import com.ruml.ecommerce.core.order.factory.response.OrderResponse;
import com.ruml.ecommerce.core.order.port.OrderPort;
import com.ruml.ecommerce.core.perfume.entity.PerfumeEntity;
import com.ruml.ecommerce.core.perfume.identity.PerfumeId;
import com.ruml.ecommerce.core.perfume.port.PerfumePort;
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
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DefaultSubmitOrderCommandTest {

    @Mock
    private OrderPort orderPort;

    @Mock
    private PerfumePort perfumePort;

    @AfterEach
    void tearDown() {
        RequesterContextHolder.clearContext();
    }

    @Test
    void usesAuthoritativeCatalogPriceAndAuthenticatedRequesterId() {
        PerfumeId perfumeId = new PerfumeId("perfume-uuid-0001");
        PerfumeEntity perfume = new PerfumeEntity(
                perfumeId, "Royal Oud", new BigDecimal("95.00"), null, null, null, 20);
        when(perfumePort.findById(perfumeId)).thenReturn(Optional.of(perfume));

        RequesterContextHolder.setContext(new RequesterContext("buyer-a", Set.of("ROLE_CUSTOMER"), Locale.ENGLISH));
        DefaultSubmitOrderCommand command = new DefaultSubmitOrderCommand(orderPort, perfumePort);

        SubmitOrderRequest request = new SubmitOrderRequest("spoofed-victim-id", List.of(new CartItemRequest("perfume-uuid-0001", 2)));
        OrderResponse response = command.execute(request);

        ArgumentCaptor<OrderEntity> captor = ArgumentCaptor.forClass(OrderEntity.class);
        verify(orderPort).save(captor.capture());
        OrderEntity saved = captor.getValue();

        assertEquals("buyer-a", saved.getCustomerId());
        assertEquals("buyer-a", response.order().customerId());
        assertEquals(0, new BigDecimal("95.00").compareTo(saved.getItems().get(0).getUnitPrice()));
        assertEquals(0, new BigDecimal("190.00").compareTo(saved.getSubtotal()));
        assertEquals(0, new BigDecimal("218.50").compareTo(saved.getTotal()));
    }

    @Test
    void marksGuestOrderWhenUnauthenticatedAndIgnoresTamperedCustomerId() {
        PerfumeId perfumeId = new PerfumeId("perfume-uuid-0002");
        PerfumeEntity perfume = new PerfumeEntity(
                perfumeId, "Nour", new BigDecimal("120.00"), null, null, null, 10);
        when(perfumePort.findById(perfumeId)).thenReturn(Optional.of(perfume));

        DefaultSubmitOrderCommand command = new DefaultSubmitOrderCommand(orderPort, perfumePort);
        OrderResponse response = command.execute(
                new SubmitOrderRequest("victim-user", List.of(new CartItemRequest("perfume-uuid-0002", 1))));

        assertNotEquals("victim-user", response.order().customerId());
        assertTrue(response.order().customerId().startsWith(DefaultSubmitOrderCommand.GUEST_PREFIX));
    }

    @Test
    void throwsPerfumeNotFoundWhenCatalogIdDoesNotExist() {
        when(perfumePort.findById(new PerfumeId("missing"))).thenReturn(Optional.empty());
        DefaultSubmitOrderCommand command = new DefaultSubmitOrderCommand(orderPort, perfumePort);

        DomainException ex = assertThrows(DomainException.class,
                () -> command.execute(new SubmitOrderRequest("c-1", List.of(new CartItemRequest("missing", 1)))));
        assertEquals("PERFUME_NOT_FOUND", ex.getCode());
        verifyNoInteractions(orderPort);
    }

    @Test
    void rejectsEmptyItemsAndNonPositiveQuantities() {
        DefaultSubmitOrderCommand command = new DefaultSubmitOrderCommand(orderPort, perfumePort);

        DomainException emptyEx = assertThrows(DomainException.class,
                () -> command.execute(new SubmitOrderRequest("c-1", List.of())));
        assertEquals("EMPTY_ORDER_ITEMS", emptyEx.getCode());

        PerfumeId perfumeId = new PerfumeId("perfume-uuid-0001");
        PerfumeEntity perfume = new PerfumeEntity(
                perfumeId, "Royal Oud", new BigDecimal("95.00"), null, null, null, 20);
        when(perfumePort.findById(perfumeId)).thenReturn(Optional.of(perfume));

        assertThrows(IllegalArgumentException.class,
                () -> command.execute(new SubmitOrderRequest("c-1", List.of(new CartItemRequest("perfume-uuid-0001", -1)))));
        verifyNoInteractions(orderPort);
    }
}
