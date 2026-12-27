package com.ruml.ecommerce.core.b2b.usecase;

import java.math.BigDecimal;

public interface ConvertQuoteToOrderUseCase {
    ConvertQuoteToOrderResult execute(String quoteId, String customerId);

    record ConvertQuoteToOrderResult(
            String quoteId,
            String quoteStatus,
            String orderId,
            String orderStatus,
            BigDecimal total
    ) {}
}
