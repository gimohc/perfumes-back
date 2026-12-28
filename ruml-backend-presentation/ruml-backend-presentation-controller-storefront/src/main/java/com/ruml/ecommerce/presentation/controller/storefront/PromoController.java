package com.ruml.ecommerce.presentation.controller.storefront;

import com.ruml.ecommerce.core.order.port.PromoCodePort.DiscountType;
import com.ruml.ecommerce.core.order.usecase.PromoService;
import com.ruml.ecommerce.core.order.usecase.PromoService.PromoCalculation;
import com.ruml.ecommerce.core.shared.dao.pagination.PaginationMapper;
import com.ruml.ecommerce.core.shared.entity.pagination.PageQuery;
import com.ruml.ecommerce.core.shared.entity.pagination.PageResult;
import com.ruml.ecommerce.core.shared.exception.DomainException;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContext;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContextHolder;
import com.ruml.ecommerce.core.storefront.dao.PromoCodeRepository;
import com.ruml.ecommerce.core.storefront.entity.PromoCodeEntity;
import com.ruml.ecommerce.presentation.controller.shared.AuditedAdminAction;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Locale;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Promos", description = "Promo codes validation & admin management API")
public class PromoController {

    private static final Set<String> SORT_FIELDS = Set.of("id", "code", "createdAt", "expiresAt", "usedCount");

    private final PromoCodeRepository promoCodeRepository;
    private final PromoService promoService;

    public PromoController(PromoCodeRepository promoCodeRepository, PromoService promoService) {
        this.promoCodeRepository = promoCodeRepository;
        this.promoService = promoService;
    }

    @PostMapping("/api/promos/validate")
    @Transactional(readOnly = true)
    @Operation(summary = "Validate a promo code against a subtotal")
    public ResponseEntity<ValidatePromoResponse> validate(@Valid @RequestBody ValidatePromoRequest request) {
        RequesterContext ctx = RequesterContextHolder.getContext();
        String userId = (ctx != null && ctx.userId() != null && !ctx.userId().isBlank())
                ? ctx.userId()
                : null;
        PromoCalculation calc = promoService.validateAndCalculate(
                request.code(),
                request.subtotal(),
                userId,
                request.email());
        return ResponseEntity.ok(new ValidatePromoResponse(
                true,
                calc.code(),
                calc.discountType().name(),
                calc.value(),
                calc.discountAmount(),
                calc.discountedSubtotal(),
                calc.stackable()));
    }

    @GetMapping("/api/admin/promos")
    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @Operation(summary = "List promo codes (Admin only)")
    public ResponseEntity<PageResult<PromoDto>> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDirection) {
        PageQuery query = new PageQuery(page, size, sortBy, sortDirection);
        Pageable pageable = PaginationMapper.toPageable(query, SORT_FIELDS);
        Page<PromoCodeEntity> result = promoCodeRepository.findAll(pageable);
        return ResponseEntity.ok(PaginationMapper.toPageResult(result, PromoDto::from));
    }

    @GetMapping("/api/admin/promos/{id}")
    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @Operation(summary = "Get promo code by ID (Admin only)")
    public ResponseEntity<PromoDto> getById(@PathVariable String id) {
        PromoCodeEntity entity = promoCodeRepository.findById(id)
                .orElseThrow(() -> new DomainException("PROMO_NOT_FOUND", "Promo code not found"));
        return ResponseEntity.ok(PromoDto.from(entity));
    }

    @PostMapping("/api/admin/promos")
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @AuditedAdminAction(action = "PROMO_CREATE", resource = "promo_code")
    @Operation(summary = "Create promo code (Admin only)")
    public ResponseEntity<PromoDto> create(@Valid @RequestBody PromoRequest req) {
        String normalizedCode = req.code().trim().toUpperCase(Locale.ROOT);
        DiscountType type = parseDiscountType(req.discountType());
        validateDiscountRules(type, req.value(), req.startsAt(), req.expiresAt());

        if (promoCodeRepository.existsByCodeIgnoreCase(normalizedCode)) {
            throw new DomainException("CONFLICT", "A promo code with code '" + normalizedCode + "' already exists");
        }

        PromoCodeEntity entity = new PromoCodeEntity(
                UUID.randomUUID().toString(),
                normalizedCode,
                type.name(),
                req.value(),
                req.minOrderJod() != null ? req.minOrderJod() : BigDecimal.ZERO,
                req.maxUses(),
                req.perUserLimit(),
                req.startsAt(),
                req.expiresAt(),
                req.isActive() != null ? req.isActive() : true,
                req.stackable() != null ? req.stackable() : false,
                req.description(),
                null);
        return ResponseEntity.status(HttpStatus.CREATED).body(PromoDto.from(promoCodeRepository.save(entity)));
    }

    @PutMapping("/api/admin/promos/{id}")
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @AuditedAdminAction(action = "PROMO_UPDATE", resource = "promo_code")
    @Operation(summary = "Update promo code (Admin only)")
    public ResponseEntity<PromoDto> update(@PathVariable String id, @Valid @RequestBody PromoRequest req) {
        PromoCodeEntity entity = promoCodeRepository.findById(id)
                .orElseThrow(() -> new DomainException("PROMO_NOT_FOUND", "Promo code not found"));

        String normalizedCode = req.code().trim().toUpperCase(Locale.ROOT);
        DiscountType type = parseDiscountType(req.discountType());
        validateDiscountRules(type, req.value(), req.startsAt(), req.expiresAt());

        if (promoCodeRepository.existsByCodeIgnoreCaseAndIdNot(normalizedCode, id)) {
            throw new DomainException("CONFLICT", "A promo code with code '" + normalizedCode + "' already exists");
        }

        entity.update(
                normalizedCode,
                type.name(),
                req.value(),
                req.minOrderJod(),
                req.maxUses(),
                req.perUserLimit(),
                req.startsAt(),
                req.expiresAt(),
                req.isActive(),
                req.stackable(),
                req.description());
        return ResponseEntity.ok(PromoDto.from(promoCodeRepository.save(entity)));
    }

    @DeleteMapping("/api/admin/promos/{id}")
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @AuditedAdminAction(action = "PROMO_DELETE", resource = "promo_code")
    @Operation(summary = "Delete promo code (Admin only)")
    public ResponseEntity<Void> delete(@PathVariable String id) {
        if (!promoCodeRepository.existsById(id)) {
            throw new DomainException("PROMO_NOT_FOUND", "Promo code not found");
        }
        promoCodeRepository.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    private static DiscountType parseDiscountType(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new DomainException("INVALID_DISCOUNT_TYPE", "Discount type must be PERCENTAGE or FIXED");
        }
        try {
            return DiscountType.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new DomainException("INVALID_DISCOUNT_TYPE", "Discount type must be PERCENTAGE or FIXED");
        }
    }

    private static void validateDiscountRules(DiscountType type, BigDecimal value, Instant startsAt, Instant expiresAt) {
        if (value == null || value.compareTo(BigDecimal.ZERO) <= 0) {
            throw new DomainException("INVALID_DISCOUNT_VALUE", "Discount value must be greater than zero");
        }
        if (type == DiscountType.PERCENTAGE && value.compareTo(new BigDecimal("100")) > 0) {
            throw new DomainException("INVALID_DISCOUNT_VALUE", "Percentage discount cannot exceed 100");
        }
        if (startsAt != null && expiresAt != null && expiresAt.isBefore(startsAt)) {
            throw new DomainException("INVALID_DATE_RANGE", "Expiry timestamp must be after start timestamp");
        }
    }

    public record ValidatePromoRequest(
            @NotBlank @Size(max = 64) String code,
            @NotNull @DecimalMin("0.00") BigDecimal subtotal,
            @Email @Size(max = 255) String email
    ) {}

    public record ValidatePromoResponse(
            boolean valid,
            String code,
            String discountType,
            BigDecimal value,
            BigDecimal discountAmount,
            BigDecimal discountedSubtotal,
            boolean stackable
    ) {}

    public record PromoDto(
            String id,
            String code,
            String discountType,
            BigDecimal value,
            BigDecimal minOrderJod,
            Integer maxUses,
            int usedCount,
            Integer perUserLimit,
            Instant startsAt,
            Instant expiresAt,
            boolean isActive,
            boolean stackable,
            String description,
            String issuedToEmail,
            Instant createdAt,
            Instant updatedAt
    ) {
        static PromoDto from(PromoCodeEntity e) {
            return new PromoDto(
                    e.getId(),
                    e.getCode(),
                    e.getDiscountType(),
                    e.getValue(),
                    e.getMinOrderJod(),
                    e.getMaxUses(),
                    e.getUsedCount(),
                    e.getPerUserLimit(),
                    e.getStartsAt(),
                    e.getExpiresAt(),
                    e.isActive(),
                    e.isStackable(),
                    e.getDescription(),
                    e.getIssuedToEmail(),
                    e.getCreatedAt(),
                    e.getUpdatedAt());
        }
    }

    public record PromoRequest(
            @NotBlank @Size(max = 64) String code,
            @NotBlank String discountType,
            @NotNull @DecimalMin("0.01") BigDecimal value,
            @DecimalMin("0.00") BigDecimal minOrderJod,
            @Min(1) Integer maxUses,
            @Min(1) Integer perUserLimit,
            Instant startsAt,
            Instant expiresAt,
            Boolean isActive,
            Boolean stackable,
            @Size(max = 500) String description
    ) {}
}
