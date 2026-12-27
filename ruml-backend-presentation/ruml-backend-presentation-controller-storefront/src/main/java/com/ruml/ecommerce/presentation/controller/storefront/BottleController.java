package com.ruml.ecommerce.presentation.controller.storefront;

import com.ruml.ecommerce.core.shared.dao.pagination.PaginationMapper;
import com.ruml.ecommerce.core.shared.entity.pagination.PageQuery;
import com.ruml.ecommerce.core.shared.entity.pagination.PageResult;
import com.ruml.ecommerce.core.shared.exception.DomainException;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContext;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContextHolder;
import com.ruml.ecommerce.core.storefront.dao.BottleRepository;
import com.ruml.ecommerce.core.storefront.entity.BottleEntity;
import com.ruml.ecommerce.presentation.controller.shared.AuditedAdminAction;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Bottles", description = "Bottle styles catalog API")
@RequestMapping("/api/bottles")
public class BottleController {

    private static final Set<String> SORT_FIELDS = Set.of("id", "titleEn", "price", "stockQuantity", "createdAt");

    private final BottleRepository bottleRepository;

    public BottleController(BottleRepository bottleRepository) {
        this.bottleRepository = bottleRepository;
    }

    @GetMapping
    @Transactional(readOnly = true)
    @Operation(summary = "List bottles (paginated)")
    public ResponseEntity<PageResult<BottleDto>> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDirection,
            @RequestParam(defaultValue = "false") boolean admin) {
        PageQuery query = new PageQuery(page, size, sortBy, sortDirection);
        Pageable pageable = PaginationMapper.toPageable(query, SORT_FIELDS);
        RequesterContext ctx = RequesterContextHolder.getContext();
        boolean includeInactive = admin && ctx != null && ctx.isAdmin();
        Page<BottleEntity> result = includeInactive
                ? bottleRepository.findAll(pageable)
                : bottleRepository.findByIsActiveTrue(pageable);
        return ResponseEntity.ok(PaginationMapper.toPageResult(result, BottleDto::from));
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    @Operation(summary = "Get bottle by ID")
    public ResponseEntity<BottleDto> getById(@PathVariable String id) {
        BottleEntity entity = bottleRepository.findById(id)
                .orElseThrow(() -> new DomainException("BOTTLE_NOT_FOUND", "Bottle not found"));
        return ResponseEntity.ok(BottleDto.from(entity));
    }

    @PostMapping
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @AuditedAdminAction(action = "BOTTLE_CREATE", resource = "bottle")
    @Operation(summary = "Create bottle (Admin only)")
    public ResponseEntity<BottleDto> create(@Valid @RequestBody BottleRequest req) {
        BottleEntity entity = new BottleEntity(
                UUID.randomUUID().toString(),
                req.titleEn(), req.titleAr(), req.capacityEn(), req.variantEn(), req.variantAr(),
                req.subEn(), req.subAr(), req.imageUrl(), req.price(),
                req.stockQuantity() != null ? req.stockQuantity() : 0,
                req.isActive() != null ? req.isActive() : true
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(BottleDto.from(bottleRepository.save(entity)));
    }

    @PutMapping("/{id}")
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @AuditedAdminAction(action = "BOTTLE_UPDATE", resource = "bottle")
    @Operation(summary = "Update bottle (Admin only)")
    public ResponseEntity<BottleDto> update(@PathVariable String id, @Valid @RequestBody BottleRequest req) {
        BottleEntity entity = bottleRepository.findById(id)
                .orElseThrow(() -> new DomainException("BOTTLE_NOT_FOUND", "Bottle not found"));
        entity.update(req.titleEn(), req.titleAr(), req.capacityEn(), req.variantEn(), req.variantAr(),
                req.subEn(), req.subAr(), req.imageUrl(), req.price(), req.stockQuantity(), req.isActive());
        return ResponseEntity.ok(BottleDto.from(bottleRepository.save(entity)));
    }

    @DeleteMapping("/{id}")
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @AuditedAdminAction(action = "BOTTLE_DELETE", resource = "bottle")
    @Operation(summary = "Delete bottle (Admin only)")
    public ResponseEntity<Void> delete(@PathVariable String id) {
        if (!bottleRepository.existsById(id)) {
            throw new DomainException("BOTTLE_NOT_FOUND", "Bottle not found");
        }
        bottleRepository.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    public record BottleDto(
            String id, String titleEn, String titleAr, String capacityEn,
            String variantEn, String variantAr, String subEn, String subAr,
            String imageUrl, BigDecimal price, int stockQuantity, boolean isActive
    ) {
        static BottleDto from(BottleEntity e) {
            return new BottleDto(e.getId(), e.getTitleEn(), e.getTitleAr(), e.getCapacityEn(),
                    e.getVariantEn(), e.getVariantAr(), e.getSubEn(), e.getSubAr(),
                    e.getImageUrl(), e.getPrice(), e.getStockQuantity(), e.isActive());
        }
    }

    public record BottleRequest(
            @NotBlank @Size(max = 255) String titleEn,
            @NotBlank @Size(max = 255) String titleAr,
            @Size(max = 100) String capacityEn,
            @Size(max = 255) String variantEn,
            @Size(max = 255) String variantAr,
            @Size(max = 500) String subEn,
            @Size(max = 500) String subAr,
            @Size(max = 1024) String imageUrl,
            @NotNull @DecimalMin("0.00") BigDecimal price,
            @Min(0) Integer stockQuantity,
            Boolean isActive
    ) {}
}
