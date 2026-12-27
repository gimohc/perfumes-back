package com.ruml.ecommerce.presentation.controller.storefront;

import com.ruml.ecommerce.core.inventory.usecase.InventoryService;
import com.ruml.ecommerce.core.perfume.dao.jpa.PerfumeRepository;
import com.ruml.ecommerce.core.perfume.dao.jpa.ProductVariantRepository;
import com.ruml.ecommerce.core.perfume.entity.PerfumeEntity;
import com.ruml.ecommerce.core.perfume.entity.ProductVariantEntity;
import com.ruml.ecommerce.core.perfume.entity.value.StockStatus;
import com.ruml.ecommerce.core.perfume.identity.PerfumeId;
import com.ruml.ecommerce.core.shared.dao.pagination.PaginationMapper;
import com.ruml.ecommerce.core.shared.entity.pagination.PageQuery;
import com.ruml.ecommerce.core.shared.entity.pagination.PageResult;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContext;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContextHolder;
import com.ruml.ecommerce.presentation.controller.shared.AuditedAdminAction;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Admin Inventory", description = "Admin variant inventory overview & stock adjustment API")
@RequestMapping("/api/admin/inventory")
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
public class AdminInventoryController {

    private static final Set<String> SORT_FIELDS =
            Set.of("id", "perfumeId", "sku", "volumeMl", "stockQuantity", "reservedQuantity", "lowStockThreshold");

    private final ProductVariantRepository variantRepository;
    private final PerfumeRepository perfumeRepository;
    private final InventoryService inventoryService;

    public AdminInventoryController(
            ProductVariantRepository variantRepository,
            PerfumeRepository perfumeRepository,
            InventoryService inventoryService) {
        this.variantRepository = variantRepository;
        this.perfumeRepository = perfumeRepository;
        this.inventoryService = inventoryService;
    }

    @GetMapping
    @Transactional(readOnly = true)
    @Operation(summary = "List product variant inventory with low-stock alert flags")
    public ResponseEntity<PageResult<InventoryVariantDto>> getInventory(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "sku") String sortBy,
            @RequestParam(defaultValue = "ASC") String sortDirection,
            @RequestParam(defaultValue = "false") boolean lowStockOnly) {

        String effectiveSortBy = "createdAt".equals(sortBy) ? "sku" : sortBy;
        PageQuery query = new PageQuery(page, size, effectiveSortBy, sortDirection);
        Pageable pageable = PaginationMapper.toPageable(query, SORT_FIELDS);

        Map<String, String> perfumeNames = perfumeRepository.findAll().stream()
                .collect(Collectors.toMap(p -> p.getId().value(), PerfumeEntity::getTitleEn, (a, b) -> a));

        if (lowStockOnly) {
            List<InventoryVariantDto> lowStock = variantRepository.findAll(pageable.getSort()).stream()
                    .map(v -> InventoryVariantDto.from(v, perfumeNames.getOrDefault(v.getPerfumeId(), v.getPerfumeId())))
                    .filter(InventoryVariantDto::lowStock)
                    .toList();
            int start = Math.min((int) pageable.getOffset(), lowStock.size());
            int end = Math.min(start + pageable.getPageSize(), lowStock.size());
            Page<InventoryVariantDto> lowPage =
                    new PageImpl<>(lowStock.subList(start, end), pageable, lowStock.size());
            return ResponseEntity.ok(PaginationMapper.toPageResult(lowPage));
        }

        Page<ProductVariantEntity> result = variantRepository.findAll(pageable);
        return ResponseEntity.ok(PaginationMapper.toPageResult(
                result,
                v -> InventoryVariantDto.from(v, perfumeNames.getOrDefault(v.getPerfumeId(), v.getPerfumeId()))));
    }

    @PostMapping("/{variantId}/adjust")
    @Transactional
    @AuditedAdminAction(action = "INVENTORY_ADJUST", resource = "variant")
    @Operation(summary = "Adjust stock for a product variant with a required reason")
    public ResponseEntity<InventoryVariantDto> adjustStock(
            @PathVariable String variantId,
            @Valid @RequestBody AdjustInventoryRequest request) {
        RequesterContext ctx = RequesterContextHolder.getContext();
        String adminId = (ctx != null && ctx.userId() != null) ? ctx.userId() : "admin";
        ProductVariantEntity updated =
                inventoryService.adjustStock(variantId, request.delta(), request.reason(), adminId);
        String perfumeName = perfumeRepository.findById(new PerfumeId(updated.getPerfumeId()))
                .map(PerfumeEntity::getTitleEn)
                .orElse(updated.getPerfumeId());
        return ResponseEntity.ok(InventoryVariantDto.from(updated, perfumeName));
    }

    public record AdjustInventoryRequest(
            @NotNull(message = "Adjustment delta is required") Integer delta,
            @NotBlank(message = "Reason is required") @Size(max = 500) String reason
    ) {}

    public record InventoryVariantDto(
            String id,
            String variantId,
            String perfumeId,
            String perfumeName,
            String bottleId,
            String sku,
            int volumeMl,
            BigDecimal priceJod,
            int totalStock,
            int reservedStock,
            int availableStock,
            int lowStockThreshold,
            StockStatus stockStatus,
            boolean lowStock,
            boolean isActive
    ) {
        static InventoryVariantDto from(ProductVariantEntity v, String perfumeName) {
            int available = v.getAvailableStock();
            return new InventoryVariantDto(
                    v.getId(),
                    v.getId(),
                    v.getPerfumeId(),
                    perfumeName,
                    v.getBottleId(),
                    v.getSku(),
                    v.getVolumeMl(),
                    v.getPriceJod(),
                    v.getStockQuantity(),
                    v.getReservedQuantity(),
                    available,
                    v.getLowStockThreshold(),
                    v.getStockStatus(),
                    available <= v.getLowStockThreshold(),
                    v.isActive()
            );
        }
    }
}
