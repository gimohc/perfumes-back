package com.ruml.ecommerce.presentation.controller.storefront;

import com.ruml.ecommerce.core.shared.dao.pagination.PaginationMapper;
import com.ruml.ecommerce.core.shared.entity.pagination.PageQuery;
import com.ruml.ecommerce.core.shared.entity.pagination.PageResult;
import com.ruml.ecommerce.core.shared.exception.DomainException;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContext;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContextHolder;
import com.ruml.ecommerce.core.storefront.dao.CarFreshenerRepository;
import com.ruml.ecommerce.core.storefront.entity.CarFreshenerEntity;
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
@Tag(name = "Car Fresheners", description = "Car fresheners catalog API")
@RequestMapping("/api/car-fresheners")
public class CarFreshenerController {

    private static final Set<String> SORT_FIELDS = Set.of("id", "titleEn", "price", "moq", "stockQuantity", "createdAt");

    private final CarFreshenerRepository repository;

    public CarFreshenerController(CarFreshenerRepository repository) {
        this.repository = repository;
    }

    @GetMapping
    @Transactional(readOnly = true)
    @Operation(summary = "List car fresheners (paginated)")
    public ResponseEntity<PageResult<CarFreshenerDto>> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDirection,
            @RequestParam(defaultValue = "false") boolean admin) {
        PageQuery query = new PageQuery(page, size, sortBy, sortDirection);
        Pageable pageable = PaginationMapper.toPageable(query, SORT_FIELDS);
        RequesterContext ctx = RequesterContextHolder.getContext();
        boolean includeInactive = admin && ctx != null && ctx.isAdmin();
        Page<CarFreshenerEntity> result = includeInactive
                ? repository.findAll(pageable)
                : repository.findByIsActiveTrue(pageable);
        return ResponseEntity.ok(PaginationMapper.toPageResult(result, CarFreshenerDto::from));
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    @Operation(summary = "Get car freshener by ID")
    public ResponseEntity<CarFreshenerDto> getById(@PathVariable String id) {
        CarFreshenerEntity entity = repository.findById(id)
                .orElseThrow(() -> new DomainException("CAR_FRESHENER_NOT_FOUND", "Car freshener not found"));
        return ResponseEntity.ok(CarFreshenerDto.from(entity));
    }

    @PostMapping
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @AuditedAdminAction(action = "CAR_FRESHENER_CREATE", resource = "car_freshener")
    @Operation(summary = "Create car freshener (Admin only)")
    public ResponseEntity<CarFreshenerDto> create(@Valid @RequestBody CarFreshenerRequest req) {
        CarFreshenerEntity entity = new CarFreshenerEntity(
                UUID.randomUUID().toString(),
                req.titleEn(), req.titleAr(), req.scentId(), req.logoUrl(), req.defaultText(),
                req.price(), req.moq() != null ? req.moq() : 1,
                req.stockQuantity() != null ? req.stockQuantity() : 0,
                req.isActive() != null ? req.isActive() : true
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(CarFreshenerDto.from(repository.save(entity)));
    }

    @PutMapping("/{id}")
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @AuditedAdminAction(action = "CAR_FRESHENER_UPDATE", resource = "car_freshener")
    @Operation(summary = "Update car freshener (Admin only)")
    public ResponseEntity<CarFreshenerDto> update(@PathVariable String id, @Valid @RequestBody CarFreshenerRequest req) {
        CarFreshenerEntity entity = repository.findById(id)
                .orElseThrow(() -> new DomainException("CAR_FRESHENER_NOT_FOUND", "Car freshener not found"));
        entity.update(req.titleEn(), req.titleAr(), req.scentId(), req.logoUrl(), req.defaultText(),
                req.price(), req.moq(), req.stockQuantity(), req.isActive());
        return ResponseEntity.ok(CarFreshenerDto.from(repository.save(entity)));
    }

    @DeleteMapping("/{id}")
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @AuditedAdminAction(action = "CAR_FRESHENER_DELETE", resource = "car_freshener")
    @Operation(summary = "Delete car freshener (Admin only)")
    public ResponseEntity<Void> delete(@PathVariable String id) {
        if (!repository.existsById(id)) {
            throw new DomainException("CAR_FRESHENER_NOT_FOUND", "Car freshener not found");
        }
        repository.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    public record CarFreshenerDto(
            String id, String titleEn, String titleAr, String scentId, String logoUrl,
            String defaultText, BigDecimal price, int moq, int stockQuantity, boolean isActive
    ) {
        static CarFreshenerDto from(CarFreshenerEntity e) {
            return new CarFreshenerDto(e.getId(), e.getTitleEn(), e.getTitleAr(), e.getScentId(),
                    e.getLogoUrl(), e.getDefaultText(), e.getPrice(), e.getMoq(),
                    e.getStockQuantity(), e.isActive());
        }
    }

    public record CarFreshenerRequest(
            @NotBlank @Size(max = 255) String titleEn,
            @NotBlank @Size(max = 255) String titleAr,
            @Size(max = 255) String scentId,
            @Size(max = 1024) String logoUrl,
            @Size(max = 255) String defaultText,
            @NotNull @DecimalMin("0.00") BigDecimal price,
            @Min(1) Integer moq,
            @Min(0) Integer stockQuantity,
            Boolean isActive
    ) {}
}
