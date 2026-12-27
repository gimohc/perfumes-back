package com.ruml.ecommerce.core.store.entity;

import com.ruml.ecommerce.core.shared.entity.Entity;
import com.ruml.ecommerce.core.store.identity.StoreId;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@jakarta.persistence.Entity
@Table(name = "stores")
public class StoreEntity implements Entity<StoreId> {

    public static final BigDecimal DEFAULT_TAX_RATE = new BigDecimal("0.1600");
    public static final BigDecimal DEFAULT_USD_EXCHANGE_RATE = new BigDecimal("1.4100");
    
    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "id"))
    private StoreId id;

    @Column(name = "currency", nullable = false, length = 10)
    private String currency;

    @Column(name = "minimum_order_quantity", nullable = false)
    private int minimumOrderQuantity;

    @Column(name = "free_shipping_threshold", precision = 19, scale = 2)
    private java.math.BigDecimal freeShippingThreshold;

    @Column(name = "contact_email")
    private String contactEmail;

    @Column(name = "contact_phone", length = 50)
    private String contactPhone;

    @Column(name = "address_en", length = 500)
    private String addressEn;

    @Column(name = "address_ar", length = 500)
    private String addressAr;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "delivery_fees", columnDefinition = "jsonb")
    private Map<String, Object> deliveryFees;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "working_hours", columnDefinition = "jsonb")
    private List<Map<String, Object>> workingHours;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "holidays", columnDefinition = "jsonb")
    private List<Map<String, Object>> holidays;

    @Column(name = "cliq_alias", length = 100)
    private String cliqAlias;

    @Column(name = "cliq_bank_en")
    private String cliqBankEn;

    @Column(name = "cliq_bank_ar")
    private String cliqBankAr;

    @Column(name = "car_freshener_moq", nullable = false)
    private int carFreshenerMoq = 10;

    @Column(name = "b2b_moq", nullable = false)
    private int b2bMoq = 50;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "freshener_prices", columnDefinition = "jsonb")
    private Map<String, BigDecimal> freshenerPrices;

    @Column(name = "tax_rate", nullable = false, precision = 5, scale = 4)
    private BigDecimal taxRate = DEFAULT_TAX_RATE;

    @Column(name = "tax_inclusive", nullable = false)
    private boolean taxInclusive = false;

    @Column(name = "usd_exchange_rate", nullable = false, precision = 10, scale = 4)
    private BigDecimal usdExchangeRate = DEFAULT_USD_EXCHANGE_RATE;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    protected StoreEntity() {
        // JPA requires default constructor
    }

    public StoreEntity(StoreId id, String currency, int minimumOrderQuantity, java.math.BigDecimal freeShippingThreshold, String contactEmail, String contactPhone) {
        this.id = id;
        this.currency = currency;
        this.minimumOrderQuantity = minimumOrderQuantity;
        this.freeShippingThreshold = freeShippingThreshold;
        this.contactEmail = contactEmail;
        this.contactPhone = contactPhone;
    }

    @Override
    public StoreId getId() {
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

    public String getCurrency() { return currency; }
    public int getMinimumOrderQuantity() { return minimumOrderQuantity; }
    public java.math.BigDecimal getFreeShippingThreshold() { return freeShippingThreshold; }
    public String getContactEmail() { return contactEmail; }
    public String getContactPhone() { return contactPhone; }
    public String getAddressEn() { return addressEn; }
    public String getAddressAr() { return addressAr; }
    public Map<String, Object> getDeliveryFees() { return deliveryFees; }
    public List<Map<String, Object>> getWorkingHours() { return workingHours; }
    public List<Map<String, Object>> getHolidays() { return holidays; }
    public String getCliqAlias() { return cliqAlias; }
    public String getCliqBankEn() { return cliqBankEn; }
    public String getCliqBankAr() { return cliqBankAr; }
    public int getCarFreshenerMoq() { return carFreshenerMoq; }
    public int getB2bMoq() { return b2bMoq; }
    public Map<String, BigDecimal> getFreshenerPrices() { return freshenerPrices; }
    public BigDecimal getTaxRate() { return taxRate != null ? taxRate : DEFAULT_TAX_RATE; }
    public boolean isTaxInclusive() { return taxInclusive; }
    public BigDecimal getUsdExchangeRate() { return usdExchangeRate != null ? usdExchangeRate : DEFAULT_USD_EXCHANGE_RATE; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public Long getVersion() { return version; }

    public void updateSettings(String currency, int minimumOrderQuantity, BigDecimal freeShippingThreshold, String contactEmail, String contactPhone) {
        this.currency = currency;
        this.minimumOrderQuantity = minimumOrderQuantity;
        this.freeShippingThreshold = freeShippingThreshold;
        this.contactEmail = contactEmail;
        this.contactPhone = contactPhone;
    }

    public void updateExtendedSettings(
            String addressEn,
            String addressAr,
            Map<String, Object> deliveryFees,
            List<Map<String, Object>> workingHours,
            List<Map<String, Object>> holidays,
            String cliqAlias,
            String cliqBankEn,
            String cliqBankAr,
            Integer carFreshenerMoq,
            Integer b2bMoq,
            Map<String, BigDecimal> freshenerPrices) {
        if (addressEn != null) this.addressEn = addressEn;
        if (addressAr != null) this.addressAr = addressAr;
        if (deliveryFees != null) this.deliveryFees = deliveryFees;
        if (workingHours != null) this.workingHours = workingHours;
        if (holidays != null) this.holidays = holidays;
        if (cliqAlias != null) this.cliqAlias = cliqAlias;
        if (cliqBankEn != null) this.cliqBankEn = cliqBankEn;
        if (cliqBankAr != null) this.cliqBankAr = cliqBankAr;
        if (carFreshenerMoq != null && carFreshenerMoq > 0) this.carFreshenerMoq = carFreshenerMoq;
        if (b2bMoq != null && b2bMoq > 0) this.b2bMoq = b2bMoq;
        if (freshenerPrices != null) this.freshenerPrices = freshenerPrices;
    }

    public void updatePricingSettings(BigDecimal taxRate, Boolean taxInclusive, BigDecimal usdExchangeRate) {
        if (taxRate != null) {
            if (taxRate.compareTo(BigDecimal.ZERO) < 0 || taxRate.compareTo(BigDecimal.ONE) > 0) {
                throw new IllegalArgumentException("Tax rate must be between 0 and 1");
            }
            this.taxRate = taxRate;
        }
        if (taxInclusive != null) {
            this.taxInclusive = taxInclusive;
        }
        if (usdExchangeRate != null) {
            if (usdExchangeRate.compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException("USD exchange rate must be positive");
            }
            this.usdExchangeRate = usdExchangeRate;
        }
    }
}
