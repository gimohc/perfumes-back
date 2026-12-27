package com.ruml.ecommerce.core.payment.entity;

import com.ruml.ecommerce.core.shared.entity.Entity;
import com.ruml.ecommerce.core.shared.exception.DomainException;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;

@jakarta.persistence.Entity
@Table(name = "payment_intents")
public class PaymentIntentEntity implements Entity<PaymentIntentId> {

    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "id"))
    private PaymentIntentId id;

    @Column(name = "order_id", nullable = false)
    private String orderId;

    @Column(name = "amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(name = "currency", nullable = false, length = 10)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 50)
    private PaymentStatus status;

    @Column(name = "idempotency_key", nullable = false, unique = true)
    private String idempotencyKey;

    @Column(name = "gateway_transaction_id")
    private String gatewayTransactionId;

    @Column(name = "redirect_url", length = 1024)
    private String redirectUrl;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    protected PaymentIntentEntity() {}

    public PaymentIntentEntity(PaymentIntentId id, String orderId, BigDecimal amount, String currency, String idempotencyKey) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new DomainException("INVALID_AMOUNT", "Payment amount must be strictly positive");
        }
        
        this.id = id;
        this.orderId = orderId;
        this.amount = amount;
        this.currency = currency;
        this.status = PaymentStatus.PENDING;
        this.idempotencyKey = idempotencyKey;
    }

    public void markAsSuccess(String transactionId) {
        if (this.status == PaymentStatus.SUCCESS) {
            // Idempotent success
            return;
        }
        if (this.status == PaymentStatus.FAILED || this.status == PaymentStatus.EXPIRED
                || this.status == PaymentStatus.REFUNDED || this.status == PaymentStatus.PARTIALLY_REFUNDED) {
            throw new DomainException("INVALID_TRANSITION", "Cannot transition " + this.status + " payment to success");
        }
        this.status = PaymentStatus.SUCCESS;
        this.gatewayTransactionId = transactionId;
    }

    public void markAsFailed(String transactionId) {
        if (this.status == PaymentStatus.FAILED) {
            // Idempotent failure
            return;
        }
        if (this.status == PaymentStatus.SUCCESS || this.status == PaymentStatus.REFUNDED
                || this.status == PaymentStatus.PARTIALLY_REFUNDED) {
            throw new DomainException("INVALID_TRANSITION", "Cannot transition " + this.status + " payment to failed");
        }
        this.status = PaymentStatus.FAILED;
        this.gatewayTransactionId = transactionId;
    }

    public void markAsExpired() {
        if (this.status == PaymentStatus.EXPIRED) {
            return;
        }
        if (this.status != PaymentStatus.PENDING) {
            throw new DomainException("INVALID_TRANSITION", "Only PENDING payments can be marked expired");
        }
        this.status = PaymentStatus.EXPIRED;
    }

    public void markAsRefunded(String refundId, boolean partial) {
        if (this.status == PaymentStatus.REFUNDED && !partial) {
            return;
        }
        if (this.status != PaymentStatus.SUCCESS && this.status != PaymentStatus.PARTIALLY_REFUNDED) {
            throw new DomainException("INVALID_TRANSITION", "Only succeeded payments can be refunded");
        }
        this.status = partial ? PaymentStatus.PARTIALLY_REFUNDED : PaymentStatus.REFUNDED;
        if (refundId != null && !refundId.isBlank() && (this.gatewayTransactionId == null || this.gatewayTransactionId.isBlank())) {
            this.gatewayTransactionId = refundId;
        }
    }

    public void setRedirectUrl(String redirectUrl) {
        this.redirectUrl = redirectUrl;
    }

    @Override
    public PaymentIntentId getId() {
        return id;
    }

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        if (this.createdAt == null) {
            this.createdAt = now;
        }
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public String getOrderId() { return orderId; }
    public BigDecimal getAmount() { return amount; }
    public String getCurrency() { return currency; }
    public PaymentStatus getStatus() { return status; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public String getGatewayTransactionId() { return gatewayTransactionId; }
    public String getRedirectUrl() { return redirectUrl; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public Long getVersion() { return version; }
}
