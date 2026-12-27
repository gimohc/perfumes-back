package com.ruml.ecommerce.core.b2b.usecase;

import com.ruml.ecommerce.core.b2b.factory.response.NegotiateQuoteResponse;

public interface RejectQuoteUseCase {
    NegotiateQuoteResponse execute(String quoteId);
}
