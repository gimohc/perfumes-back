package com.ruml.ecommerce.core.b2b.usecase;

import com.ruml.ecommerce.core.b2b.factory.response.NegotiateQuoteResponse;

public interface ApproveQuoteUseCase {
    NegotiateQuoteResponse execute(String quoteId);
}
