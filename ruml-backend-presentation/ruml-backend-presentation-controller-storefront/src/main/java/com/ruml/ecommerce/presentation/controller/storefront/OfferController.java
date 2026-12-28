package com.ruml.ecommerce.presentation.controller.storefront;

import com.ruml.ecommerce.core.shared.dao.pagination.PaginationMapper;
import com.ruml.ecommerce.core.shared.entity.pagination.PageQuery;
import com.ruml.ecommerce.core.shared.entity.pagination.PageResult;
import com.ruml.ecommerce.core.shared.exception.DomainException;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContext;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContextHolder;
import com.ruml.ecommerce.core.storefront.dao.OfferRepository;
import com.ruml.ecommerce.core.storefront.entity.OfferEntity;
import com.ruml.ecommerce.presentation.controller.shared.AuditedAdminAction;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;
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
@Tag(name = "Offers", description = "Bundles & promotional offers API")
@RequestMapping("/api/offers")
public class OfferController {

    private static final Set<String> SORT_FIELDS = Set.of("id", "titleEn", "price", "createdAt");

    private final OfferRepository repository;

    public OfferController(OfferRepository repository) {
        this.repository = repository;
    }

    @GetMapping
    @Transactional(readOnly = true)
    @Operation(summary = "List offers (paginated)")
    public ResponseEntity<PageResult<OfferDto>> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDirection,
            @RequestParam(defaultValue = "false") boolean admin) {
        PageQuery query = new PageQuery(page, size, sortBy, sortDirection);
        Pageable pageable = PaginationMapper.toPageable(query, SORT_FIELDS);
        RequesterContext ctx = RequesterContextHolder.getContext();
        boolean includeInactive = admin && ctx != null && ctx.isAdmin();
        Page<OfferEntity> result = includeInactive
                ? repository.findAll(pageable)
                : repository.findByIsActiveTrue(pageable);
        return ResponseEntity.ok(PaginationMapper.toPageResult(result, OfferDto::from));
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    @Operation(summary = "Get offer by ID")
    public ResponseEntity<OfferDto> getById(@PathVariable String id) {
        OfferEntity entity = repository.findById(id)
                .orElseThrow(() -> new DomainException("OFFER_NOT_FOUND", "Offer not found"));
        return ResponseEntity.ok(OfferDto.from(entity));
    }

    @PostMapping
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @AuditedAdminAction(action = "OFFER_CREATE", resource = "offer")
    @Operation(summary = "Create offer (Admin only)")
    public ResponseEntity<OfferDto> create(@Valid @RequestBody OfferRequest req) {
        OfferEntity entity = new OfferEntity(
                UUID.randomUUID().toString(),
                req.titleEn(), req.titleAr(), req.subtitleEn(), req.subtitleAr(),
                req.price(), req.originalPrice(), req.savings(), req.imageUrl(),
                req.featuresEn(), req.featuresAr(),
                req.isActive() != null ? req.isActive() : true
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(OfferDto.from(repository.save(entity)));
    }

    @PutMapping("/{id}")
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @AuditedAdminAction(action = "OFFER_UPDATE", resource = "offer")
    @Operation(summary = "Update offer (Admin only)")
    public ResponseEntity<OfferDto> update(@PathVariable String id, @Valid @RequestBody OfferRequest req) {
        OfferEntity entity = repository.findById(id)
                .orElseThrow(() -> new DomainException("OFFER_NOT_FOUND", "Offer not found"));
        entity.update(req.titleEn(), req.titleAr(), req.subtitleEn(), req.subtitleAr(),
                req.price(), req.originalPrice(), req.savings(), req.imageUrl(),
                req.featuresEn(), req.featuresAr(), req.isActive());
        return ResponseEntity.ok(OfferDto.from(repository.save(entity)));
    }

    @DeleteMapping("/{id}")
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @AuditedAdminAction(action = "OFFER_DELETE", resource = "offer")
    @Operation(summary = "Delete offer (Admin only)")
    public ResponseEntity<Void> delete(@PathVariable String id) {
        if (!repository.existsById(id)) {
            throw new DomainException("OFFER_NOT_FOUND", "Offer not found");
        }
        repository.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    public record OfferDto(
            String id, String titleEn, String titleAr, String subtitleEn, String subtitleAr,
            BigDecimal price, BigDecimal originalPrice, BigDecimal savings, String imageUrl,
            List<String> featuresEn, List<String> featuresAr, boolean isActive
    ) {
        static OfferDto from(OfferEntity e) {
            return new OfferDto(e.getId(), e.getTitleEn(), e.getTitleAr(), e.getSubtitleEn(),
                    e.getSubtitleAr(), e.getPrice(), e.getOriginalPrice(), e.getSavings(),
                    e.getImageUrl(), e.getFeaturesEn(), e.getFeaturesAr(), e.isActive());
        }
    }

    public record OfferRequest(
            @NotBlank @Size(max = 255) String titleEn,
            @NotBlank @Size(max = 255) String titleAr,
            @Size(max = 500) String subtitleEn,
            @Size(max = 500) String subtitleAr,
            @NotNull @DecimalMin("0.00") BigDecimal price,
            @DecimalMin("0.00") BigDecimal originalPrice,
            @DecimalMin("0.00") BigDecimal savings,
            @Size(max = 1024) String imageUrl,
            List<String> featuresEn,
            List<String> featuresAr,
            Boolean isActive
    ) {}
}
