package com.ruml.ecommerce.core.payment.port;

import com.ruml.ecommerce.core.payment.entity.PaymentIntentEntity;
import java.math.BigDecimal;

public interface PaymentGatewayPort {
    String generatePaymentUrl(PaymentIntentEntity intent);
    boolean verifyWebhookSignature(String payload, String signature);

    default String createRefund(PaymentIntentEntity intent, BigDecimal amount, String reason) {
        throw new UnsupportedOperationException("Refunds are not supported by this payment gateway");
    }
}
