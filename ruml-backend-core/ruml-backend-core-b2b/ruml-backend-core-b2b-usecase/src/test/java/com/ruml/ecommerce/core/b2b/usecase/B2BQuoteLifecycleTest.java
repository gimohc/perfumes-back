package com.ruml.ecommerce.core.b2b.usecase;

import com.ruml.ecommerce.core.b2b.entity.B2BQuoteEntity;
import com.ruml.ecommerce.core.b2b.entity.B2BQuoteId;
import com.ruml.ecommerce.core.b2b.entity.NegotiatedTerms;
import com.ruml.ecommerce.core.b2b.entity.QuoteItem;
import com.ruml.ecommerce.core.b2b.entity.QuoteStatus;
import com.ruml.ecommerce.core.b2b.factory.request.NegotiateQuoteRequest;
import com.ruml.ecommerce.core.b2b.factory.response.NegotiateQuoteResponse;
import com.ruml.ecommerce.core.b2b.port.B2BQuotePort;
import com.ruml.ecommerce.core.b2b.usecase.ConvertQuoteToOrderUseCase.ConvertQuoteToOrderResult;
import com.ruml.ecommerce.core.b2b.usecase.impl.DefaultApproveQuoteUseCase;
import com.ruml.ecommerce.core.b2b.usecase.impl.DefaultConvertQuoteToOrderUseCase;
import com.ruml.ecommerce.core.b2b.usecase.impl.DefaultNegotiateQuoteUseCase;
import com.ruml.ecommerce.core.b2b.usecase.impl.DefaultRejectQuoteUseCase;
import com.ruml.ecommerce.core.order.entity.OrderEntity;
import com.ruml.ecommerce.core.order.port.OrderPort;
import com.ruml.ecommerce.core.shared.exception.DomainException;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class B2BQuoteLifecycleTest {

    private B2BQuoteEntity submittedQuote(String id, int qty) {
        B2BQuoteEntity quote = new B2BQuoteEntity(new B2BQuoteId(id), "corp@acme.jo", "Acme Corp");
        quote.addItem(new QuoteItem("perfume-uuid-0001", qty));
        quote.submit();
        return quote;
    }

    @Test
    void negotiateApproveAndConvertQuoteToOrderSucceeds() {
        B2BQuotePort quotePort = mock(B2BQuotePort.class);
        OrderPort orderPort = mock(OrderPort.class);
        B2BQuoteEntity quote = submittedQuote("q-1", 50);

        when(quotePort.findById(new B2BQuoteId("q-1"))).thenReturn(Optional.of(quote));
        when(quotePort.save(any(B2BQuoteEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        Instant future = Instant.now().plus(14, ChronoUnit.DAYS);
        NegotiateQuoteResponse negotiated = new DefaultNegotiateQuoteUseCase(quotePort).execute(
                new NegotiateQuoteRequest("q-1", new BigDecimal("42.00"), 50, future));
        assertEquals(QuoteStatus.IN_NEGOTIATION.name(), negotiated.status());

        NegotiateQuoteResponse approved = new DefaultApproveQuoteUseCase(quotePort).execute("q-1");
        assertEquals(QuoteStatus.APPROVED.name(), approved.status());

        ConvertQuoteToOrderResult converted =
                new DefaultConvertQuoteToOrderUseCase(quotePort, orderPort).execute("q-1", "admin-1");
        assertEquals(QuoteStatus.CONVERTED.name(), converted.quoteStatus());
        assertEquals("PENDING_PAYMENT", converted.orderStatus());
        assertEquals(0, new BigDecimal("2436.00").compareTo(converted.total())); // 50*42 = 2100 + 16% VAT = 2436

        ArgumentCaptor<OrderEntity> captor = ArgumentCaptor.forClass(OrderEntity.class);
        verify(orderPort).save(captor.capture());
        assertEquals("admin-1", captor.getValue().getCustomerId());
        assertEquals(50, captor.getValue().getItems().get(0).getQuantity());
    }

    @Test
    void rejectsExpiredOrInvalidTermsAndAllowsRejectingSubmittedQuote() {
        B2BQuotePort quotePort = mock(B2BQuotePort.class);
        B2BQuoteEntity quote = submittedQuote("q-2", 50);
        when(quotePort.findById(new B2BQuoteId("q-2"))).thenReturn(Optional.of(quote));
        when(quotePort.save(any(B2BQuoteEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThrows(DomainException.class, () -> quote.negotiate(
                new NegotiatedTerms(BigDecimal.ZERO, 50, Instant.now().plus(5, ChronoUnit.DAYS))));
        assertThrows(DomainException.class, () -> quote.negotiate(
                new NegotiatedTerms(new BigDecimal("10.00"), 0, Instant.now().plus(5, ChronoUnit.DAYS))));
        assertThrows(DomainException.class, () -> quote.negotiate(
                new NegotiatedTerms(new BigDecimal("10.00"), 50, Instant.now().minus(1, ChronoUnit.DAYS))));

        NegotiateQuoteResponse rejected = new DefaultRejectQuoteUseCase(quotePort).execute("q-2");
        assertEquals(QuoteStatus.REJECTED.name(), rejected.status());
    }
}
