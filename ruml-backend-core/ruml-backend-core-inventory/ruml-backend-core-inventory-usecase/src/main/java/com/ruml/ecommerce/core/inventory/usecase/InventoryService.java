package com.ruml.ecommerce.core.inventory.usecase;

import com.ruml.ecommerce.core.inventory.entity.InventoryMovementEntity;
import com.ruml.ecommerce.core.inventory.entity.InventoryMovementType;
import com.ruml.ecommerce.core.inventory.port.InventoryMovementPort;
import com.ruml.ecommerce.core.perfume.entity.ProductVariantEntity;
import com.ruml.ecommerce.core.perfume.port.ProductVariantPort;
import com.ruml.ecommerce.core.shared.exception.DomainException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.transaction.annotation.Transactional;

public class InventoryService {

    public record ReservationItem(String variantId, int quantity, int moq) {
        public ReservationItem(String variantId, int quantity) {
            this(variantId, quantity, 1);
        }
    }

    private record AggregatedReservation(int quantity, int moq) {}

    private final ProductVariantPort variantPort;
    private final InventoryMovementPort movementPort;

    public InventoryService(ProductVariantPort variantPort, InventoryMovementPort movementPort) {
        this.variantPort = variantPort;
        this.movementPort = movementPort;
    }

    @Transactional
    public void reserveForOrder(String orderId, List<ReservationItem> items) {
        reserveForOrder(orderId, items, null);
    }

    @Transactional
    public void reserveForOrder(String orderId, List<ReservationItem> items, String actorId) {
        if (orderId == null || orderId.isBlank()) {
            throw new DomainException("INVALID_ORDER_ID", "Order ID must not be blank");
        }
        if (items == null || items.isEmpty()) {
            return;
        }

        // TreeMap guarantees deterministic sorted variantId ascending order to prevent deadlocks.
        Map<String, AggregatedReservation> aggregated = new TreeMap<>();
        for (ReservationItem item : items) {
            if (item == null || item.variantId() == null || item.variantId().isBlank()) {
                throw new DomainException("INVALID_VARIANT_ID", "Variant ID must not be blank");
            }
            if (item.quantity() <= 0) {
                throw new DomainException("INVALID_QUANTITY", "Reservation quantity must be strictly positive");
            }
            String variantId = item.variantId().trim();
            int effectiveMoq = Math.max(1, item.moq());
            aggregated.merge(
                    variantId,
                    new AggregatedReservation(item.quantity(), effectiveMoq),
                    (a, b) -> new AggregatedReservation(
                            Math.addExact(a.quantity(), b.quantity()),
                            Math.max(a.moq(), b.moq())));
        }

        for (Map.Entry<String, AggregatedReservation> entry : aggregated.entrySet()) {
            if (entry.getValue().quantity() < entry.getValue().moq()) {
                throw new DomainException(
                        "MOQ_NOT_MET",
                        "Minimum order quantity for variant " + entry.getKey() + " is " + entry.getValue().moq());
            }
        }

        List<String> sortedIds = new ArrayList<>(aggregated.keySet());
        Map<String, ProductVariantEntity> lockedById = variantPort.findAllByIdInForUpdate(sortedIds).stream()
                .collect(Collectors.toMap(ProductVariantEntity::getId, Function.identity()));

        for (String variantId : sortedIds) {
            ProductVariantEntity variant = lockedById.get(variantId);
            if (variant == null || !variant.isActive()) {
                throw new DomainException("VARIANT_NOT_FOUND", "Variant not found: " + variantId);
            }
            if (movementPort.existsByOrderIdAndVariantIdAndType(orderId, variantId, InventoryMovementType.RESERVE)) {
                continue;
            }
            int qty = aggregated.get(variantId).quantity();
            variant.reserve(qty);
            variantPort.save(variant);
            movementPort.save(new InventoryMovementEntity(
                    variantId,
                    orderId,
                    -qty,
                    InventoryMovementType.RESERVE,
                    "Order stock reservation",
                    actorId));
        }
    }

    @Transactional
    public void deductReserved(String orderId) {
        deductReserved(orderId, null);
    }

    @Transactional
    public void deductReserved(String orderId, String actorId) {
        if (orderId == null || orderId.isBlank()) {
            throw new DomainException("INVALID_ORDER_ID", "Order ID must not be blank");
        }
        Map<String, Integer> reservedByVariant = aggregateReservedQuantities(orderId);
        if (reservedByVariant.isEmpty()) {
            return;
        }

        List<String> sortedIds = new ArrayList<>(reservedByVariant.keySet());
        Map<String, ProductVariantEntity> lockedById = variantPort.findAllByIdInForUpdate(sortedIds).stream()
                .collect(Collectors.toMap(ProductVariantEntity::getId, Function.identity()));

        // Re-check inside lock for strict idempotency under concurrent calls.
        if (movementPort.existsByOrderIdAndType(orderId, InventoryMovementType.DEDUCT)
                || movementPort.existsByOrderIdAndType(orderId, InventoryMovementType.RELEASE)) {
            return;
        }

        for (String variantId : sortedIds) {
            ProductVariantEntity variant = lockedById.get(variantId);
            if (variant == null) {
                throw new DomainException("VARIANT_NOT_FOUND", "Variant not found: " + variantId);
            }
            if (movementPort.existsByOrderIdAndVariantIdAndType(orderId, variantId, InventoryMovementType.DEDUCT)) {
                continue;
            }
            int qty = reservedByVariant.get(variantId);
            variant.deduct(qty);
            variantPort.save(variant);
            movementPort.save(new InventoryMovementEntity(
                    variantId,
                    orderId,
                    -qty,
                    InventoryMovementType.DEDUCT,
                    "Payment confirmed stock deduction",
                    actorId));
        }
    }

    @Transactional
    public void releaseForOrder(String orderId, String reason) {
        releaseForOrder(orderId, reason, null);
    }

    @Transactional
    public void releaseForOrder(String orderId, String reason, String actorId) {
        if (orderId == null || orderId.isBlank()) {
            throw new DomainException("INVALID_ORDER_ID", "Order ID must not be blank");
        }
        Map<String, Integer> reservedByVariant = aggregateReservedQuantities(orderId);
        if (reservedByVariant.isEmpty()) {
            return;
        }

        List<String> sortedIds = new ArrayList<>(reservedByVariant.keySet());
        Map<String, ProductVariantEntity> lockedById = variantPort.findAllByIdInForUpdate(sortedIds).stream()
                .collect(Collectors.toMap(ProductVariantEntity::getId, Function.identity()));

        // Re-check inside lock for strict idempotency under concurrent calls.
        if (movementPort.existsByOrderIdAndType(orderId, InventoryMovementType.RELEASE)
                || movementPort.existsByOrderIdAndType(orderId, InventoryMovementType.DEDUCT)) {
            return;
        }

        for (String variantId : sortedIds) {
            ProductVariantEntity variant = lockedById.get(variantId);
            if (variant == null) {
                throw new DomainException("VARIANT_NOT_FOUND", "Variant not found: " + variantId);
            }
            if (movementPort.existsByOrderIdAndVariantIdAndType(orderId, variantId, InventoryMovementType.RELEASE)) {
                continue;
            }
            int qty = reservedByVariant.get(variantId);
            variant.release(qty);
            variantPort.save(variant);
            movementPort.save(new InventoryMovementEntity(
                    variantId,
                    orderId,
                    qty,
                    InventoryMovementType.RELEASE,
                    reason != null && !reason.isBlank() ? reason : "Order reservation released",
                    actorId));
        }
    }

    @Transactional
    public ProductVariantEntity adjustStock(String variantId, int delta, String reason, String adminId) {
        if (variantId == null || variantId.isBlank()) {
            throw new DomainException("INVALID_VARIANT_ID", "Variant ID must not be blank");
        }
        if (delta == 0) {
            throw new DomainException("INVALID_QUANTITY", "Stock adjustment delta must be non-zero");
        }
        ProductVariantEntity variant = variantPort.findByIdForUpdate(variantId.trim())
                .orElseThrow(() -> new DomainException("VARIANT_NOT_FOUND", "Variant not found: " + variantId));
        variant.adjustStock(delta);
        ProductVariantEntity saved = variantPort.save(variant);
        movementPort.save(new InventoryMovementEntity(
                saved.getId(),
                null,
                delta,
                InventoryMovementType.ADMIN_ADJUST,
                reason != null && !reason.isBlank() ? reason : "Admin stock adjustment",
                adminId));
        return saved;
    }

    private Map<String, Integer> aggregateReservedQuantities(String orderId) {
        List<InventoryMovementEntity> reserves =
                movementPort.findByOrderIdAndType(orderId, InventoryMovementType.RESERVE);
        Map<String, Integer> byVariant = new TreeMap<>();
        for (InventoryMovementEntity m : reserves) {
            if (m.getVariantId() == null || m.getVariantId().isBlank()) {
                continue;
            }
            int qty = Math.abs(m.getDelta());
            if (qty > 0) {
                byVariant.merge(m.getVariantId(), qty, Math::addExact);
            }
        }
        return byVariant;
    }
}
