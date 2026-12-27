package com.ruml.ecommerce.core.inventory.usecase;

import com.ruml.ecommerce.core.inventory.entity.InventoryMovementEntity;
import com.ruml.ecommerce.core.inventory.entity.InventoryMovementType;
import com.ruml.ecommerce.core.inventory.port.InventoryMovementPort;
import com.ruml.ecommerce.core.inventory.usecase.InventoryService.ReservationItem;
import com.ruml.ecommerce.core.perfume.entity.ProductVariantEntity;
import com.ruml.ecommerce.core.perfume.port.ProductVariantPort;
import com.ruml.ecommerce.core.shared.exception.DomainException;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InventoryServiceTest {

    @Mock
    private ProductVariantPort variantPort;

    @Mock
    private InventoryMovementPort movementPort;

    private InventoryService service() {
        return new InventoryService(variantPort, movementPort);
    }

    private ProductVariantEntity variant(String id, int stock, int reserved) {
        return new ProductVariantEntity(
                id, "perfume-1", "bottle-1", "SKU-" + id,
                100, new BigDecimal("50.00"), stock, reserved, 5, true);
    }

    @Test
    void reservesInSortedVariantOrderAndAggregatesDuplicates() {
        ProductVariantEntity varA = variant("var-a", 10, 0);
        ProductVariantEntity varB = variant("var-b", 10, 0);
        when(variantPort.findAllByIdInForUpdate(List.of("var-a", "var-b")))
                .thenReturn(List.of(varA, varB));

        service().reserveForOrder("order-1", List.of(
                new ReservationItem("var-b", 2, 1),
                new ReservationItem("var-a", 1, 1),
                new ReservationItem("var-a", 2, 1)),
                "user-1");

        assertEquals(3, varA.getReservedQuantity());
        assertEquals(7, varA.getAvailableStock());
        assertEquals(2, varB.getReservedQuantity());
        assertEquals(8, varB.getAvailableStock());

        ArgumentCaptor<InventoryMovementEntity> captor = ArgumentCaptor.forClass(InventoryMovementEntity.class);
        verify(movementPort, org.mockito.Mockito.times(2)).save(captor.capture());
        assertEquals(-3, captor.getAllValues().get(0).getDelta());
        assertEquals("var-a", captor.getAllValues().get(0).getVariantId());
        assertEquals(InventoryMovementType.RESERVE, captor.getAllValues().get(0).getType());
        assertEquals(-2, captor.getAllValues().get(1).getDelta());
        assertEquals("var-b", captor.getAllValues().get(1).getVariantId());
    }

    @Test
    void rejectsInsufficientStockAndMoqViolation() {
        ProductVariantEntity varA = variant("var-a", 3, 2);
        when(variantPort.findAllByIdInForUpdate(List.of("var-a"))).thenReturn(List.of(varA));

        DomainException oos = assertThrows(DomainException.class,
                () -> service().reserveForOrder("order-1", List.of(new ReservationItem("var-a", 2, 1))));
        assertEquals("OUT_OF_STOCK", oos.getCode());
        verify(movementPort, never()).save(any());

        DomainException moq = assertThrows(DomainException.class,
                () -> service().reserveForOrder("order-2", List.of(new ReservationItem("var-a", 2, 5))));
        assertEquals("MOQ_NOT_MET", moq.getCode());
    }

    @Test
    void deductReservedIsIdempotent() {
        ProductVariantEntity varA = variant("var-a", 5, 2);
        InventoryMovementEntity reserve = new InventoryMovementEntity(
                "var-a", "order-1", -2, InventoryMovementType.RESERVE, "reserve", "u-1");
        when(movementPort.findByOrderIdAndType("order-1", InventoryMovementType.RESERVE))
                .thenReturn(List.of(reserve));
        when(variantPort.findAllByIdInForUpdate(List.of("var-a"))).thenReturn(List.of(varA));
        when(movementPort.existsByOrderIdAndType("order-1", InventoryMovementType.DEDUCT))
                .thenReturn(false, true);

        service().deductReserved("order-1");
        service().deductReserved("order-1");

        assertEquals(3, varA.getStockQuantity());
        assertEquals(0, varA.getReservedQuantity());
        verify(movementPort, org.mockito.Mockito.times(1)).save(any());
    }

    @Test
    void releaseForOrderRestoresAvailableAndIsIdempotent() {
        ProductVariantEntity varA = variant("var-a", 5, 2);
        InventoryMovementEntity reserve = new InventoryMovementEntity(
                "var-a", "order-1", -2, InventoryMovementType.RESERVE, "reserve", "u-1");
        when(movementPort.findByOrderIdAndType("order-1", InventoryMovementType.RESERVE))
                .thenReturn(List.of(reserve));
        when(variantPort.findAllByIdInForUpdate(List.of("var-a"))).thenReturn(List.of(varA));
        when(movementPort.existsByOrderIdAndType("order-1", InventoryMovementType.RELEASE))
                .thenReturn(false, true);

        service().releaseForOrder("order-1", "CANCELLED");
        service().releaseForOrder("order-1", "CANCELLED");

        assertEquals(5, varA.getStockQuantity());
        assertEquals(0, varA.getReservedQuantity());
        assertEquals(5, varA.getAvailableStock());
        ArgumentCaptor<InventoryMovementEntity> captor = ArgumentCaptor.forClass(InventoryMovementEntity.class);
        verify(movementPort, org.mockito.Mockito.times(1)).save(captor.capture());
        assertEquals(InventoryMovementType.RELEASE, captor.getValue().getType());
        assertEquals(2, captor.getValue().getDelta());
    }

    @Test
    void adjustStockUpdatesQuantityAndLogsAdminAdjust() {
        ProductVariantEntity varA = variant("var-a", 5, 2);
        when(variantPort.findByIdForUpdate("var-a")).thenReturn(Optional.of(varA));
        when(variantPort.save(varA)).thenReturn(varA);

        ProductVariantEntity updated = service().adjustStock("var-a", 10, "Restock shipment", "admin-1");
        assertEquals(15, updated.getStockQuantity());
        assertEquals(13, updated.getAvailableStock());

        ArgumentCaptor<InventoryMovementEntity> captor = ArgumentCaptor.forClass(InventoryMovementEntity.class);
        verify(movementPort).save(captor.capture());
        assertEquals(InventoryMovementType.ADMIN_ADJUST, captor.getValue().getType());
        assertEquals(10, captor.getValue().getDelta());
        assertEquals("admin-1", captor.getValue().getActorId());

        assertThrows(DomainException.class,
                () -> service().adjustStock("var-a", -14, "Too low", "admin-1"));
    }
}
