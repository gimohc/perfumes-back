package com.ruml.ecommerce.core.b2b.usecase.impl;

import com.ruml.ecommerce.core.b2b.entity.B2BQuoteEntity;
import com.ruml.ecommerce.core.b2b.entity.B2BQuoteId;
import com.ruml.ecommerce.core.b2b.factory.response.NegotiateQuoteResponse;
import com.ruml.ecommerce.core.b2b.port.B2BQuotePort;
import com.ruml.ecommerce.core.b2b.usecase.ApproveQuoteUseCase;
import com.ruml.ecommerce.core.shared.event.B2bQuoteApprovedEvent;
import com.ruml.ecommerce.core.shared.exception.DomainException;
import com.ruml.ecommerce.core.shared.port.EventPublisherPort;
import org.springframework.transaction.annotation.Transactional;

public class DefaultApproveQuoteUseCase implements ApproveQuoteUseCase {

    private final B2BQuotePort quotePort;
    private final EventPublisherPort eventPublisher;

    public DefaultApproveQuoteUseCase(B2BQuotePort quotePort) {
        this(quotePort, null);
    }

    public DefaultApproveQuoteUseCase(B2BQuotePort quotePort, EventPublisherPort eventPublisher) {
        this.quotePort = quotePort;
        this.eventPublisher = eventPublisher;
    }

    @Override
    @Transactional
    public NegotiateQuoteResponse execute(String quoteId) {
        if (quoteId == null || quoteId.isBlank()) {
            throw new IllegalArgumentException("Quote ID must not be blank");
        }
        B2BQuoteEntity quote = quotePort.findById(new B2BQuoteId(quoteId))
                .orElseThrow(() -> new DomainException("QUOTE_NOT_FOUND", "Quote not found"));
        quote.approve();
        B2BQuoteEntity saved = quotePort.save(quote);
        if (eventPublisher != null && saved.getCustomerEmail() != null && !saved.getCustomerEmail().isBlank()) {
            eventPublisher.publish(new B2bQuoteApprovedEvent(
                    saved.getId().value(),
                    saved.getCustomerEmail(),
                    saved.getCompanyName(),
                    saved.getTerms() != null ? saved.getTerms().customPrice() : null,
                    saved.getTerms() != null ? saved.getTerms().minOrderQuantity() : null,
                    saved.getTerms() != null ? saved.getTerms().expirationDate() : null,
                    null));
        }
        return new NegotiateQuoteResponse(saved.getId().value(), saved.getStatus().name());
    }
}
