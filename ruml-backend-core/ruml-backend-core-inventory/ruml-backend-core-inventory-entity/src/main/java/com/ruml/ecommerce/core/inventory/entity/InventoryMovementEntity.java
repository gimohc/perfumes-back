package com.ruml.ecommerce.core.inventory.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "inventory_movements")
public class InventoryMovementEntity {

    @Id
    @Column(name = "id", nullable = false)
    private String id;

    @Column(name = "variant_id")
    private String variantId;

    @Column(name = "order_id")
    private String orderId;

    @Column(name = "delta", nullable = false)
    private int delta;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 32)
    private InventoryMovementType type;

    @Column(name = "reason", length = 500)
    private String reason;

    @Column(name = "actor_id", length = 255)
    private String actorId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected InventoryMovementEntity() {
        // JPA requires default constructor
    }

    public InventoryMovementEntity(
            String variantId,
            String orderId,
            int delta,
            InventoryMovementType type,
            String reason,
            String actorId) {
        if (type == null) {
            throw new IllegalArgumentException("Movement type must not be null");
        }
        this.id = UUID.randomUUID().toString();
        this.variantId = variantId;
        this.orderId = orderId;
        this.delta = delta;
        this.type = type;
        this.reason = reason;
        this.actorId = actorId;
    }

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
    }

    public String getId() { return id; }
    public String getVariantId() { return variantId; }
    public String getOrderId() { return orderId; }
    public int getDelta() { return delta; }
    public InventoryMovementType getType() { return type; }
    public String getReason() { return reason; }
    public String getActorId() { return actorId; }
    public Instant getCreatedAt() { return createdAt; }
}
