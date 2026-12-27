package com.ruml.ecommerce.core.b2b.entity;

import com.ruml.ecommerce.core.shared.entity.Entity;
import com.ruml.ecommerce.core.shared.exception.DomainException;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embedded;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@jakarta.persistence.Entity
@Table(name = "b2b_quotes")
public class B2BQuoteEntity implements Entity<B2BQuoteId> {

    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "id"))
    private B2BQuoteId id;

    @Column(name = "customer_email", nullable = false)
    private String customerEmail;

    @Column(name = "company_name", nullable = false)
    private String companyName;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 50)
    private QuoteStatus status;

    @ElementCollection
    @CollectionTable(name = "b2b_quote_items", joinColumns = @JoinColumn(name = "quote_id"))
    private List<QuoteItem> items = new ArrayList<>();

    @Embedded
    private NegotiatedTerms terms;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    protected B2BQuoteEntity() {}

    public B2BQuoteEntity(B2BQuoteId id, String customerEmail, String companyName) {
        this.id = id;
        this.customerEmail = customerEmail;
        this.companyName = companyName;
        this.status = QuoteStatus.DRAFT;
    }

    @Override
    public B2BQuoteId getId() {
        return id;
    }

    public void addItem(QuoteItem item) {
        if (this.status != QuoteStatus.DRAFT) {
            throw new DomainException("INVALID_STATE", "Items can only be added to a DRAFT quote");
        }
        this.items.add(item);
    }

    public void submit() {
        if (this.status != QuoteStatus.DRAFT) {
            throw new DomainException("INVALID_TRANSITION", "Only DRAFT quotes can be submitted");
        }
        if (this.items.isEmpty()) {
            throw new DomainException("EMPTY_QUOTE", "Cannot submit an empty quote");
        }
        this.status = QuoteStatus.SUBMITTED;
    }

    public void negotiate(NegotiatedTerms terms) {
        if (this.status != QuoteStatus.SUBMITTED && this.status != QuoteStatus.IN_NEGOTIATION) {
            throw new DomainException("INVALID_TRANSITION", "Quote must be SUBMITTED or IN_NEGOTIATION to negotiate");
        }
        validateTerms(terms, Instant.now());
        this.terms = terms;
        this.status = QuoteStatus.IN_NEGOTIATION;
    }

    public void approve() {
        if (this.status != QuoteStatus.IN_NEGOTIATION) {
            throw new DomainException("INVALID_TRANSITION", "Only quotes IN_NEGOTIATION can be approved");
        }
        validateTerms(this.terms, Instant.now());
        this.status = QuoteStatus.APPROVED;
    }
    
    public void reject() {
        if (this.status != QuoteStatus.IN_NEGOTIATION && this.status != QuoteStatus.SUBMITTED) {
            throw new DomainException("INVALID_TRANSITION", "Quote must be SUBMITTED or IN_NEGOTIATION to reject");
        }
        this.status = QuoteStatus.REJECTED;
    }

    public void markConverted() {
        if (this.status != QuoteStatus.APPROVED) {
            throw new DomainException("INVALID_TRANSITION", "Only APPROVED quotes can be converted to an order");
        }
        validateTerms(this.terms, Instant.now());
        int totalQuantity = this.items.stream()
                .mapToInt(QuoteItem::requestedQuantity)
                .sum();
        if (totalQuantity < this.terms.minOrderQuantity()) {
            throw new DomainException(
                    "MOQ_NOT_MET",
                    "Requested total quantity (" + totalQuantity
                            + ") is below negotiated minimum order quantity (" + this.terms.minOrderQuantity() + ")");
        }
        this.status = QuoteStatus.CONVERTED;
    }

    private static void validateTerms(NegotiatedTerms terms, Instant now) {
        if (terms == null) {
            throw new DomainException("INVALID_TERMS", "Negotiated terms are required");
        }
        if (terms.customPrice() == null || terms.customPrice().signum() <= 0) {
            throw new DomainException("INVALID_TERMS", "Custom price must be greater than zero");
        }
        if (terms.minOrderQuantity() <= 0) {
            throw new DomainException("INVALID_TERMS", "Minimum order quantity must be greater than zero");
        }
        if (terms.expirationDate() == null || !terms.expirationDate().isAfter(now)) {
            throw new DomainException("QUOTE_EXPIRED", "Quote expiration date must be in the future");
        }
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

    // Getters
    public String getCustomerEmail() { return customerEmail; }
    public String getCompanyName() { return companyName; }
    public QuoteStatus getStatus() { return status; }
    public List<QuoteItem> getItems() { return List.copyOf(items); }
    public NegotiatedTerms getTerms() { return terms; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public Long getVersion() { return version; }
}
