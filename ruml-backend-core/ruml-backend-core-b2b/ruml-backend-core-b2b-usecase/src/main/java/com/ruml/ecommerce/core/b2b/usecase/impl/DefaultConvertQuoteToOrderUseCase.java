package com.ruml.ecommerce.core.b2b.usecase.impl;

import com.ruml.ecommerce.core.b2b.entity.B2BQuoteEntity;
import com.ruml.ecommerce.core.b2b.entity.B2BQuoteId;
import com.ruml.ecommerce.core.b2b.entity.NegotiatedTerms;
import com.ruml.ecommerce.core.b2b.entity.QuoteItem;
import com.ruml.ecommerce.core.b2b.port.B2BQuotePort;
import com.ruml.ecommerce.core.b2b.usecase.ConvertQuoteToOrderUseCase;
import com.ruml.ecommerce.core.order.entity.OrderEntity;
import com.ruml.ecommerce.core.order.entity.OrderItem;
import com.ruml.ecommerce.core.order.identity.OrderId;
import com.ruml.ecommerce.core.order.port.OrderPort;
import com.ruml.ecommerce.core.shared.exception.DomainException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.transaction.annotation.Transactional;

public class DefaultConvertQuoteToOrderUseCase implements ConvertQuoteToOrderUseCase {

    private static final BigDecimal DEFAULT_TAX_RATE = new BigDecimal("0.16");

    private final B2BQuotePort quotePort;
    private final OrderPort orderPort;

    public DefaultConvertQuoteToOrderUseCase(B2BQuotePort quotePort, OrderPort orderPort) {
        this.quotePort = quotePort;
        this.orderPort = orderPort;
    }

    @Override
    @Transactional
    public ConvertQuoteToOrderResult execute(String quoteId, String customerId) {
        if (quoteId == null || quoteId.isBlank()) {
            throw new IllegalArgumentException("Quote ID must not be blank");
        }
        B2BQuoteEntity quote = quotePort.findById(new B2BQuoteId(quoteId))
                .orElseThrow(() -> new DomainException("QUOTE_NOT_FOUND", "Quote not found"));

        quote.markConverted();
        NegotiatedTerms terms = quote.getTerms();

        List<OrderItem> orderItems = new ArrayList<>();
        for (QuoteItem qi : quote.getItems()) {
            orderItems.add(new OrderItem(
                    qi.perfumeName(),
                    qi.requestedQuantity(),
                    terms.customPrice()));
        }

        String resolvedCustomerId = (customerId != null && !customerId.isBlank())
                ? customerId
                : "b2b:" + quote.getId().value();

        OrderEntity order = new OrderEntity(
                new OrderId(UUID.randomUUID().toString()),
                resolvedCustomerId,
                orderItems,
                OrderEntity.DEFAULT_CURRENCY,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                DEFAULT_TAX_RATE,
                false,
                null,
                null,
                null,
                null,
                quote.getCompanyName(),
                quote.getCustomerEmail(),
                null);

        orderPort.save(order);
        B2BQuoteEntity savedQuote = quotePort.save(quote);

        return new ConvertQuoteToOrderResult(
                savedQuote.getId().value(),
                savedQuote.getStatus().name(),
                order.getId().value(),
                order.getStatus().name(),
                order.getTotal());
    }
}
