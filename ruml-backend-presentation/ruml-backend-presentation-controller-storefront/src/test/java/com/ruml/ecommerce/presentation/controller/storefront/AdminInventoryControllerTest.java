package com.ruml.ecommerce.presentation.controller.storefront;

import com.ruml.ecommerce.core.inventory.usecase.InventoryService;
import com.ruml.ecommerce.core.perfume.dao.jpa.PerfumeRepository;
import com.ruml.ecommerce.core.perfume.dao.jpa.ProductVariantRepository;
import com.ruml.ecommerce.core.perfume.entity.PerfumeEntity;
import com.ruml.ecommerce.core.perfume.entity.ProductVariantEntity;
import com.ruml.ecommerce.core.perfume.entity.value.BottleVolume;
import com.ruml.ecommerce.core.perfume.entity.value.Concentration;
import com.ruml.ecommerce.core.perfume.entity.value.ScentProfile;
import com.ruml.ecommerce.core.perfume.entity.value.StockStatus;
import com.ruml.ecommerce.core.perfume.identity.PerfumeId;
import com.ruml.ecommerce.core.shared.entity.pagination.PageResult;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContext;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContextHolder;
import com.ruml.ecommerce.presentation.controller.shared.AuditedAdminAction;
import com.ruml.ecommerce.presentation.controller.storefront.AdminInventoryController.AdjustInventoryRequest;
import com.ruml.ecommerce.presentation.controller.storefront.AdminInventoryController.InventoryVariantDto;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminInventoryControllerTest {

    @Mock
    private ProductVariantRepository variantRepository;

    @Mock
    private PerfumeRepository perfumeRepository;

    @Mock
    private InventoryService inventoryService;

    @AfterEach
    void tearDown() {
        RequesterContextHolder.clearContext();
    }

    @Test
    void getInventoryComputesLowStockFlagAndSupportsLowStockFilter() {
        PerfumeEntity perfume = new PerfumeEntity(
                new PerfumeId("p-1"), "Oud Royal", new BigDecimal("85.00"),
                new ScentProfile("Oud", "Rose", "Amber"), new BottleVolume(100),
                Concentration.EAU_DE_PARFUM, 20);
        ProductVariantEntity lowVariant = new ProductVariantEntity(
                "v-1", "p-1", "b-1", "RUML-OUD-50", 50, new BigDecimal("55.00"), 6, 3, 5, true);
        ProductVariantEntity healthyVariant = new ProductVariantEntity(
                "v-2", "p-1", "b-2", "RUML-OUD-100", 100, new BigDecimal("85.00"), 25, 2, 5, true);

        when(perfumeRepository.findAll()).thenReturn(List.of(perfume));
        when(variantRepository.findAll(any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(lowVariant, healthyVariant)));

        AdminInventoryController controller =
                new AdminInventoryController(variantRepository, perfumeRepository, inventoryService);

        ResponseEntity<PageResult<InventoryVariantDto>> allRes =
                controller.getInventory(0, 20, "createdAt", "ASC", false);
        assertEquals(HttpStatus.OK, allRes.getStatusCode());
        assertEquals(2, allRes.getBody().content().size());
        assertTrue(allRes.getBody().content().get(0).lowStock());
        assertEquals(3, allRes.getBody().content().get(0).availableStock());
        assertEquals(StockStatus.LOW_STOCK, allRes.getBody().content().get(0).stockStatus());
        assertFalse(allRes.getBody().content().get(1).lowStock());

        when(variantRepository.findAll(any(Sort.class)))
                .thenReturn(List.of(lowVariant, healthyVariant));
        ResponseEntity<PageResult<InventoryVariantDto>> lowOnlyRes =
                controller.getInventory(0, 20, "sku", "ASC", true);
        assertEquals(1, lowOnlyRes.getBody().content().size());
        assertEquals("v-1", lowOnlyRes.getBody().content().get(0).variantId());
    }

    @Test
    void adjustStockDelegatesToInventoryServiceAndIsAudited() throws Exception {
        Method method = AdminInventoryController.class.getMethod(
                "adjustStock", String.class, AdjustInventoryRequest.class);
        AuditedAdminAction audited = method.getAnnotation(AuditedAdminAction.class);
        assertNotNull(audited);
        assertEquals("INVENTORY_ADJUST", audited.action());

        RequesterContextHolder.setContext(new RequesterContext("admin-1", Set.of("ROLE_ADMIN"), Locale.ENGLISH));
        ProductVariantEntity adjusted = new ProductVariantEntity(
                "v-1", "p-1", "b-1", "RUML-OUD-50", 50, new BigDecimal("55.00"), 15, 0, 5, true);
        PerfumeEntity perfume = new PerfumeEntity(
                new PerfumeId("p-1"), "Oud Royal", new BigDecimal("85.00"),
                new ScentProfile("Oud", "Rose", "Amber"), new BottleVolume(100),
                Concentration.EAU_DE_PARFUM, 20);

        when(inventoryService.adjustStock("v-1", 10, "Quarterly restock", "admin-1")).thenReturn(adjusted);
        when(perfumeRepository.findById(new PerfumeId("p-1"))).thenReturn(Optional.of(perfume));

        AdminInventoryController controller =
                new AdminInventoryController(variantRepository, perfumeRepository, inventoryService);
        ResponseEntity<InventoryVariantDto> response =
                controller.adjustStock("v-1", new AdjustInventoryRequest(10, "Quarterly restock"));

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(15, response.getBody().totalStock());
        assertFalse(response.getBody().lowStock());
        verify(inventoryService).adjustStock("v-1", 10, "Quarterly restock", "admin-1");
    }
}
