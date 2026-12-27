package com.ruml.ecommerce.core.order.entity;

import com.ruml.ecommerce.core.shared.entity.Entity;
import com.ruml.ecommerce.core.order.identity.OrderId;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@jakarta.persistence.Entity
@Table(name = "orders")
public class OrderEntity implements Entity<OrderId> {

    public static final Duration RESERVATION_TTL = Duration.ofMinutes(30);
    public static final String DEFAULT_CURRENCY = "JOD";

    private static final Map<OrderStatus, Set<OrderStatus>> ALLOWED_TRANSITIONS;

    static {
        Map<OrderStatus, Set<OrderStatus>> table = new EnumMap<>(OrderStatus.class);
        table.put(OrderStatus.PENDING, EnumSet.of(
                OrderStatus.PENDING_PAYMENT,
                OrderStatus.AWAITING_CLIQ_VERIFICATION,
                OrderStatus.PAYMENT_AUTHORIZED,
                OrderStatus.PAID,
                OrderStatus.PAYMENT_FAILED,
                OrderStatus.CANCELLED));
        table.put(OrderStatus.PENDING_PAYMENT, EnumSet.of(
                OrderStatus.AWAITING_CLIQ_VERIFICATION,
                OrderStatus.PAYMENT_AUTHORIZED,
                OrderStatus.PAID,
                OrderStatus.PAYMENT_FAILED,
                OrderStatus.CANCELLED));
        table.put(OrderStatus.AWAITING_CLIQ_VERIFICATION, EnumSet.of(
                OrderStatus.PAID,
                OrderStatus.CANCELLED));
        table.put(OrderStatus.PAYMENT_AUTHORIZED, EnumSet.of(
                OrderStatus.PAID,
                OrderStatus.CONFIRMED,
                OrderStatus.PAYMENT_FAILED,
                OrderStatus.CANCELLED));
        table.put(OrderStatus.PAID, EnumSet.of(
                OrderStatus.CONFIRMED,
                OrderStatus.PROCESSING,
                OrderStatus.REFUNDED,
                OrderStatus.PARTIALLY_REFUNDED));
        table.put(OrderStatus.CONFIRMED, EnumSet.of(
                OrderStatus.PROCESSING,
                OrderStatus.SHIPPED,
                OrderStatus.REFUNDED,
                OrderStatus.PARTIALLY_REFUNDED));
        table.put(OrderStatus.PROCESSING, EnumSet.of(
                OrderStatus.SHIPPED,
                OrderStatus.REFUNDED,
                OrderStatus.PARTIALLY_REFUNDED));
        table.put(OrderStatus.SHIPPED, EnumSet.of(
                OrderStatus.DELIVERED));
        table.put(OrderStatus.DELIVERED, EnumSet.of(
                OrderStatus.REFUNDED,
                OrderStatus.PARTIALLY_REFUNDED));
        table.put(OrderStatus.PARTIALLY_REFUNDED, EnumSet.of(
                OrderStatus.REFUNDED));
        table.put(OrderStatus.PAYMENT_FAILED, EnumSet.of(
                OrderStatus.PENDING_PAYMENT,
                OrderStatus.CANCELLED));
        table.put(OrderStatus.CANCELLED, EnumSet.noneOf(OrderStatus.class));
        table.put(OrderStatus.REFUNDED, EnumSet.noneOf(OrderStatus.class));
        ALLOWED_TRANSITIONS = Collections.unmodifiableMap(table);
    }
    
    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "id"))
    private OrderId id;

    @Column(name = "customer_id", nullable = false)
    private String customerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 50)
    private OrderStatus status;

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @JoinColumn(name = "order_id", nullable = false)
    private List<OrderItem> items = new ArrayList<>();

    @Column(name = "currency", nullable = false, length = 10)
    private String currency = DEFAULT_CURRENCY;

    @Column(name = "subtotal", nullable = false, precision = 19, scale = 2)
    private BigDecimal subtotal;

    @Column(name = "discount_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal discountAmount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    @Column(name = "shipping_fee", nullable = false, precision = 19, scale = 2)
    private BigDecimal shippingFee = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    @Column(name = "tax", nullable = false, precision = 19, scale = 2)
    private BigDecimal tax;

    @Column(name = "total", nullable = false, precision = 19, scale = 2)
    private BigDecimal total;

    @Column(name = "country", length = 64)
    private String country;

    @Column(name = "governorate", length = 100)
    private String governorate;

    @Column(name = "city", length = 100)
    private String city;

    @Column(name = "street_address", length = 500)
    private String streetAddress;

    @Column(name = "customer_name", length = 255)
    private String customerName;

    @Column(name = "customer_email", length = 255)
    private String customerEmail;

    @Column(name = "customer_phone", length = 50)
    private String customerPhone;

    @Column(name = "carrier", length = 100)
    private String carrier;

    @Column(name = "tracking_number", length = 128)
    private String trackingNumber;

    @Column(name = "payment_method", length = 32)
    private String paymentMethod;

    @Column(name = "cliq_sender_ref", length = 255)
    private String cliqSenderRef;

    @Column(name = "refunded_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal refundedAmount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    @Column(name = "refund_reason", length = 500)
    private String refundReason;

    @Column(name = "refund_reference", length = 255)
    private String refundReference;

    @Column(name = "reserved_until")
    private Instant reservedUntil;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    protected OrderEntity() {
        // JPA requires default constructor
    }

    public OrderEntity(OrderId id, String customerId, List<OrderItem> items, BigDecimal taxRate) {
        this(id, customerId, items, DEFAULT_CURRENCY, BigDecimal.ZERO, BigDecimal.ZERO,
                taxRate, false, null, null, null, null, null, null, null);
    }

    public OrderEntity(
            OrderId id,
            String customerId,
            List<OrderItem> items,
            String currency,
            BigDecimal discountAmount,
            BigDecimal shippingFee,
            BigDecimal taxRate,
            boolean taxInclusive,
            String country,
            String governorate,
            String city,
            String streetAddress,
            String customerName,
            String customerEmail,
            String customerPhone) {
        if (id == null) {
            throw new IllegalArgumentException("Order ID must not be null");
        }
        if (customerId == null || customerId.isBlank()) {
            throw new IllegalArgumentException("Customer ID must not be blank");
        }
        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException("Order must contain at least one item");
        }
        if (taxRate == null || taxRate.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Tax rate must not be null or negative");
        }
        if (discountAmount != null && discountAmount.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Discount amount must not be negative");
        }
        if (shippingFee != null && shippingFee.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Shipping fee must not be negative");
        }
        this.id = id;
        this.customerId = customerId;
        this.status = OrderStatus.PENDING_PAYMENT;
        this.reservedUntil = Instant.now().plus(RESERVATION_TTL);
        this.items = new ArrayList<>(items);
        this.currency = (currency == null || currency.isBlank()) ? DEFAULT_CURRENCY : currency.trim().toUpperCase();
        this.subtotal = roundMoney(this.items.stream()
                .map(OrderItem::getTotalPrice)
                .reduce(BigDecimal.ZERO, BigDecimal::add));
        this.discountAmount = roundMoney(discountAmount != null ? discountAmount : BigDecimal.ZERO);
        this.shippingFee = roundMoney(shippingFee != null ? shippingFee : BigDecimal.ZERO);
        BigDecimal taxableBase = this.subtotal.subtract(this.discountAmount).max(BigDecimal.ZERO);
        this.tax = calculateTax(taxableBase, taxRate, taxInclusive);
        this.total = taxInclusive
                ? roundMoney(taxableBase.add(this.shippingFee))
                : roundMoney(taxableBase.add(this.tax).add(this.shippingFee));
        this.country = normalize(country);
        this.governorate = normalize(governorate);
        this.city = normalize(city);
        this.streetAddress = normalize(streetAddress);
        this.customerName = normalize(customerName);
        this.customerEmail = normalize(customerEmail);
        this.customerPhone = normalize(customerPhone);
    }

    /**
     * Computes VAT/tax rounded to 2 decimal places using {@link RoundingMode#HALF_UP}.
     * Exclusive mode (default for Jordan 16% VAT): tax = base * taxRate.
     * Inclusive mode: tax = base - base / (1 + taxRate).
     */
    public static BigDecimal calculateTax(BigDecimal taxableBase, BigDecimal taxRate, boolean taxInclusive) {
        if (taxableBase == null || taxableBase.compareTo(BigDecimal.ZERO) <= 0
                || taxRate == null || taxRate.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        if (taxInclusive) {
            BigDecimal divisor = BigDecimal.ONE.add(taxRate);
            BigDecimal net = taxableBase.divide(divisor, 10, RoundingMode.HALF_UP);
            return roundMoney(taxableBase.subtract(net));
        }
        return roundMoney(taxableBase.multiply(taxRate));
    }

    public static BigDecimal roundMoney(BigDecimal value) {
        if (value == null) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    private static String normalize(String s) {
        return (s == null || s.isBlank()) ? null : s.trim();
    }

    @Override
    public OrderId getId() {
        return id;
    }

    public String getCustomerId() {
        return customerId;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public List<OrderItem> getItems() {
        return Collections.unmodifiableList(items);
    }

    public BigDecimal getSubtotal() {
        return subtotal;
    }

    public String getCurrency() {
        return currency != null ? currency : DEFAULT_CURRENCY;
    }

    public BigDecimal getDiscountAmount() {
        return discountAmount != null ? discountAmount : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal getShippingFee() {
        return shippingFee != null ? shippingFee : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal getTax() {
        return tax;
    }

    public String getCountry() {
        return country;
    }

    public String getGovernorate() {
        return governorate;
    }

    public String getCity() {
        return city;
    }

    public String getStreetAddress() {
        return streetAddress;
    }

    public String getCustomerName() {
        return customerName;
    }

    public String getCustomerEmail() {
        return customerEmail;
    }

    public String getCustomerPhone() {
        return customerPhone;
    }

    public String getCarrier() {
        return carrier;
    }

    public String getTrackingNumber() {
        return trackingNumber;
    }

    public void setTrackingInfo(String carrier, String trackingNumber) {
        this.carrier = normalize(carrier);
        this.trackingNumber = normalize(trackingNumber);
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public void setPaymentMethod(String paymentMethod) {
        this.paymentMethod = paymentMethod == null || paymentMethod.isBlank()
                ? null
                : paymentMethod.trim().toUpperCase();
    }

    public String getCliqSenderRef() {
        return cliqSenderRef;
    }

    public BigDecimal getRefundedAmount() {
        return refundedAmount != null ? refundedAmount : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    public String getRefundReason() {
        return refundReason;
    }

    public String getRefundReference() {
        return refundReference;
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

    public BigDecimal getTotal() {
        return total;
    }

    public Instant getReservedUntil() {
        return reservedUntil;
    }

    public void setReservedUntil(Instant reservedUntil) {
        this.reservedUntil = reservedUntil;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Long getVersion() {
        return version;
    }

    public boolean canTransitionTo(OrderStatus target) {
        if (target == null || this.status == null) {
            return false;
        }
        return ALLOWED_TRANSITIONS.getOrDefault(this.status, Set.of()).contains(target);
    }

    private void assertValidTransition(OrderStatus target) {
        if (target == null) {
            throw new IllegalArgumentException("Order status must not be null");
        }
        if (!canTransitionTo(target)) {
            throw new IllegalStateException(
                    "Illegal order status transition: " + this.status + " -> " + target);
        }
    }

    public void authorizePayment() {
        assertValidTransition(OrderStatus.PAYMENT_AUTHORIZED);
        this.status = OrderStatus.PAYMENT_AUTHORIZED;
    }

    public void awaitCliqVerification(String cliqSenderRef) {
        if (cliqSenderRef == null || cliqSenderRef.isBlank()) {
            throw new IllegalArgumentException("CliQ sender reference must not be blank");
        }
        assertValidTransition(OrderStatus.AWAITING_CLIQ_VERIFICATION);
        this.paymentMethod = "CLIQ";
        this.cliqSenderRef = cliqSenderRef.trim();
        this.status = OrderStatus.AWAITING_CLIQ_VERIFICATION;
    }

    public void markPaid() {
        if (this.status == OrderStatus.PAID) {
            return;
        }
        assertValidTransition(OrderStatus.PAID);
        this.status = OrderStatus.PAID;
        this.reservedUntil = null;
    }

    public void markPaymentFailed() {
        if (this.status == OrderStatus.PAYMENT_FAILED) {
            return;
        }
        assertValidTransition(OrderStatus.PAYMENT_FAILED);
        this.status = OrderStatus.PAYMENT_FAILED;
        this.reservedUntil = null;
    }

    public void confirm() {
        assertValidTransition(OrderStatus.CONFIRMED);
        this.status = OrderStatus.CONFIRMED;
        this.reservedUntil = null;
    }

    public void startProcessing() {
        if (this.status == OrderStatus.PROCESSING) {
            return;
        }
        assertValidTransition(OrderStatus.PROCESSING);
        this.status = OrderStatus.PROCESSING;
        this.reservedUntil = null;
    }

    public void ship(String carrier, String trackingNumber) {
        if (carrier == null || carrier.isBlank()) {
            throw new IllegalArgumentException("Carrier is required to ship an order");
        }
        if (trackingNumber == null || trackingNumber.isBlank()) {
            throw new IllegalArgumentException("Tracking number is required to ship an order");
        }
        assertValidTransition(OrderStatus.SHIPPED);
        this.carrier = carrier.trim();
        this.trackingNumber = trackingNumber.trim();
        this.status = OrderStatus.SHIPPED;
        this.reservedUntil = null;
    }

    public void deliver() {
        if (this.status == OrderStatus.DELIVERED) {
            return;
        }
        assertValidTransition(OrderStatus.DELIVERED);
        this.status = OrderStatus.DELIVERED;
        this.reservedUntil = null;
    }

    public void cancel() {
        assertValidTransition(OrderStatus.CANCELLED);
        this.status = OrderStatus.CANCELLED;
        this.reservedUntil = null;
    }

    public void refund(BigDecimal amount, String reason, String refundReference) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Refund amount must be strictly positive");
        }
        BigDecimal currentRefunded = getRefundedAmount();
        BigDecimal remaining = this.total.subtract(currentRefunded);
        if (amount.compareTo(remaining) > 0) {
            throw new IllegalArgumentException(
                    "Refund amount " + amount + " exceeds remaining refundable balance " + remaining);
        }
        BigDecimal newRefunded = roundMoney(currentRefunded.add(amount));
        OrderStatus targetStatus = newRefunded.compareTo(this.total) >= 0
                ? OrderStatus.REFUNDED
                : OrderStatus.PARTIALLY_REFUNDED;
        assertValidTransition(targetStatus);
        this.refundedAmount = newRefunded;
        this.refundReason = normalize(reason);
        this.refundReference = normalize(refundReference);
        this.status = targetStatus;
        this.reservedUntil = null;
    }

    public void updateStatus(OrderStatus newStatus) {
        if (newStatus == null) {
            throw new IllegalArgumentException("Order status must not be null");
        }
        if (newStatus == this.status) {
            return;
        }
        assertValidTransition(newStatus);
        if (newStatus == OrderStatus.SHIPPED
                && ((this.carrier == null || this.carrier.isBlank())
                || (this.trackingNumber == null || this.trackingNumber.isBlank()))) {
            throw new IllegalArgumentException("Carrier and tracking number are required to ship an order");
        }
        this.status = newStatus;
        if (newStatus == OrderStatus.CANCELLED
                || newStatus == OrderStatus.PAYMENT_FAILED
                || newStatus == OrderStatus.PAID
                || newStatus == OrderStatus.CONFIRMED
                || newStatus == OrderStatus.PROCESSING
                || newStatus == OrderStatus.SHIPPED
                || newStatus == OrderStatus.DELIVERED
                || newStatus == OrderStatus.REFUNDED
                || newStatus == OrderStatus.PARTIALLY_REFUNDED) {
            this.reservedUntil = null;
        }
    }
}
