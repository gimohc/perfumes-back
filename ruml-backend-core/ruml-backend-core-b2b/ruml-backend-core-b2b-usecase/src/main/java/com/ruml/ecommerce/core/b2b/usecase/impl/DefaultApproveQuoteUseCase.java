package com.ruml.ecommerce.core.b2b.usecase.impl;

import com.ruml.ecommerce.core.b2b.entity.B2BQuoteEntity;
import com.ruml.ecommerce.core.b2b.entity.B2BQuoteId;
import com.ruml.ecommerce.core.b2b.factory.response.NegotiateQuoteResponse;
import com.ruml.ecommerce.core.b2b.port.B2BQuotePort;
import com.ruml.ecommerce.core.b2b.usecase.ApproveQuoteUseCase;
import com.ruml.ecommerce.core.shared.exception.DomainException;
import org.springframework.transaction.annotation.Transactional;

public class DefaultApproveQuoteUseCase implements ApproveQuoteUseCase {

    private final B2BQuotePort quotePort;

    public DefaultApproveQuoteUseCase(B2BQuotePort quotePort) {
        this.quotePort = quotePort;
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
        return new NegotiateQuoteResponse(saved.getId().value(), saved.getStatus().name());
    }
}
