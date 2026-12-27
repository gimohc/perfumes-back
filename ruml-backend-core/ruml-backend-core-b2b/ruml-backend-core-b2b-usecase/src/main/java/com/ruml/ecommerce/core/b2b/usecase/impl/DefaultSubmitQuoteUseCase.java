package com.ruml.ecommerce.core.b2b.usecase.impl;

import com.ruml.ecommerce.core.b2b.entity.B2BQuoteEntity;
import com.ruml.ecommerce.core.b2b.entity.B2BQuoteId;
import com.ruml.ecommerce.core.b2b.factory.request.SubmitQuoteRequest;
import com.ruml.ecommerce.core.b2b.factory.response.SubmitQuoteResponse;
import com.ruml.ecommerce.core.b2b.port.B2BQuotePort;
import com.ruml.ecommerce.core.b2b.usecase.SubmitQuoteUseCase;
import com.ruml.ecommerce.core.shared.event.B2bQuoteReceivedEvent;
import com.ruml.ecommerce.core.shared.exception.DomainException;
import com.ruml.ecommerce.core.shared.port.EventPublisherPort;

public class DefaultSubmitQuoteUseCase implements SubmitQuoteUseCase {

    private final B2BQuotePort quotePort;
    private final EventPublisherPort eventPublisher;

    public DefaultSubmitQuoteUseCase(B2BQuotePort quotePort) {
        this(quotePort, null);
    }

    public DefaultSubmitQuoteUseCase(B2BQuotePort quotePort, EventPublisherPort eventPublisher) {
        this.quotePort = quotePort;
        this.eventPublisher = eventPublisher;
    }

    @Override
    public SubmitQuoteResponse execute(SubmitQuoteRequest request) {
        B2BQuoteEntity quote = new B2BQuoteEntity(
            new B2BQuoteId(java.util.UUID.randomUUID().toString()),
            request.customerEmail(),
            request.companyName()
        );
        
        for (SubmitQuoteRequest.QuoteItemRequest itemReq : request.items()) {
            quote.addItem(new com.ruml.ecommerce.core.b2b.entity.QuoteItem(
                itemReq.perfumeId(),
                itemReq.quantity()
            ));
        }
            
        quote.submit();
        B2BQuoteEntity saved = quotePort.save(quote);
        if (eventPublisher != null && saved.getCustomerEmail() != null && !saved.getCustomerEmail().isBlank()) {
            eventPublisher.publish(new B2bQuoteReceivedEvent(
                    saved.getId().value(),
                    saved.getCustomerEmail(),
                    saved.getCompanyName(),
                    saved.getItems() != null ? saved.getItems().size() : 0,
                    null));
        }
        
        com.ruml.ecommerce.core.b2b.entity.readmodel.QuoteReadModel readModel = 
            new com.ruml.ecommerce.core.b2b.entity.readmodel.QuoteReadModel(
                saved.getId().value(),
                saved.getCustomerEmail(),
                saved.getCompanyName(),
                saved.getStatus(),
                saved.getItems(),
                saved.getTerms()
            );
        
        return new SubmitQuoteResponse(readModel);
    }
}
