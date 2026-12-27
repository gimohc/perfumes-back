package com.ruml.ecommerce.presentation.controller.perfume;

import com.ruml.ecommerce.core.perfume.dao.jpa.JpaPerfumeReadPortAdapter;
import com.ruml.ecommerce.core.perfume.dao.jpa.PerfumeRepository;
import com.ruml.ecommerce.core.perfume.dao.jpa.ProductVariantRepository;
import com.ruml.ecommerce.core.perfume.entity.PerfumeEntity;
import com.ruml.ecommerce.core.perfume.entity.ProductVariantEntity;
import com.ruml.ecommerce.core.perfume.entity.readmodel.PerfumeReadModel;
import com.ruml.ecommerce.core.perfume.entity.value.BottleVolume;
import com.ruml.ecommerce.core.perfume.entity.value.Concentration;
import com.ruml.ecommerce.core.perfume.entity.value.ScentProfile;
import com.ruml.ecommerce.core.perfume.identity.PerfumeId;
import com.ruml.ecommerce.core.shared.dao.pagination.PaginationMapper;
import com.ruml.ecommerce.core.shared.entity.pagination.PageQuery;
import com.ruml.ecommerce.core.shared.entity.pagination.PageResult;
import com.ruml.ecommerce.core.shared.exception.DomainException;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContext;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContextHolder;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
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
@Tag(name = "Perfume", description = "Perfume catalog management API")
@RequestMapping("/api/perfumes")
public class PerfumeController {

    private static final Map<String, String[]> FAMILY_LABELS = new LinkedHashMap<>();

    static {
        FAMILY_LABELS.put("all", new String[]{"All Collections", "كافة المجموعات"});
        FAMILY_LABELS.put("woody", new String[]{"Oud & Woody", "العود والخشبيات"});
        FAMILY_LABELS.put("floral", new String[]{"Royal Floral", "الزهور الملكية"});
        FAMILY_LABELS.put("oriental", new String[]{"Oriental Amber", "الشرقي والعنبر"});
        FAMILY_LABELS.put("fresh", new String[]{"Citrus & Fresh", "الحمضيات والمنعش"});
        FAMILY_LABELS.put("spicy", new String[]{"Levantine Spice", "التوابل الشامية"});
        FAMILY_LABELS.put("gourmand", new String[]{"Gourmand Vanilla", "الفانيليا الدافئة"});
    }

    private final PerfumeRepository perfumeRepository;
    private final ProductVariantRepository variantRepository;

    public PerfumeController(PerfumeRepository perfumeRepository, ProductVariantRepository variantRepository) {
        this.perfumeRepository = perfumeRepository;
        this.variantRepository = variantRepository;
    }

    @GetMapping
    @Transactional(readOnly = true)
    @Operation(summary = "List perfumes with search, family filter, and pagination")
    public ResponseEntity<PageResult<PerfumeReadModel>> listPerfumes(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDirection,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String family,
            @RequestParam(defaultValue = "false") boolean admin) {

        PageQuery query = new PageQuery(page, size, sortBy, sortDirection);
        Pageable pageable = PaginationMapper.toPageable(query, PaginationMapper.PERFUME_SORT_FIELDS);

        String normalizedQ = (q == null || q.isBlank()) ? null : q.trim();
        String normalizedFamily = (family == null || family.isBlank() || "all".equalsIgnoreCase(family.trim()))
                ? null
                : family.trim();
        RequesterContext ctx = RequesterContextHolder.getContext();
        boolean includeInactive = admin && ctx != null && ctx.isAdmin();

        Page<PerfumeEntity> result = perfumeRepository.search(normalizedQ, normalizedFamily, includeInactive, pageable);
        Map<String, List<ProductVariantEntity>> variantsByPerfume = loadActiveVariants(result.getContent());
        return ResponseEntity.ok(PaginationMapper.toPageResult(
                result,
                entity -> JpaPerfumeReadPortAdapter.toReadModel(
                        entity, variantsByPerfume.getOrDefault(entity.getId().value(), List.of()))));
    }

    @GetMapping("/families")
    @Transactional(readOnly = true)
    @Operation(summary = "List perfume olfactory families")
    public ResponseEntity<FamiliesResponse> listFamilies() {
        List<String> activeFamilies = perfumeRepository.findDistinctActiveFamilies();
        List<FamilyDto> families = new java.util.ArrayList<>();
        FAMILY_LABELS.forEach((id, labels) -> families.add(new FamilyDto(id, labels[0], labels[1])));
        for (String fam : activeFamilies) {
            String key = fam.toLowerCase(Locale.ROOT);
            if (!FAMILY_LABELS.containsKey(key)) {
                families.add(new FamilyDto(key, fam, fam));
            }
        }
        return ResponseEntity.ok(new FamiliesResponse(families));
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    @Operation(summary = "Get perfume details by ID")
    public ResponseEntity<PerfumeReadModel> getPerfume(@PathVariable String id) {
        PerfumeEntity entity = perfumeRepository.findById(new PerfumeId(id))
                .orElseThrow(() -> new DomainException("PERFUME_NOT_FOUND", "Perfume not found"));
        List<ProductVariantEntity> variants =
                variantRepository.findByPerfumeIdAndIsActiveTrueOrderByPriceJodAsc(entity.getId().value());
        return ResponseEntity.ok(JpaPerfumeReadPortAdapter.toReadModel(entity, variants));
    }

    @PostMapping
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @AuditedAdminAction(action = "PERFUME_CREATE", resource = "perfume")
    @Operation(summary = "Create a new perfume (Admin only)")
    public ResponseEntity<PerfumeReadModel> createPerfume(@Valid @RequestBody PerfumeUpsertRequest request) {
        String id = UUID.randomUUID().toString();
        String name = (request.name() != null && !request.name().isBlank())
                ? request.name().trim()
                : request.titleEn().trim();
        Concentration concentration = parseConcentration(request.concentration());
        ScentProfile profile = new ScentProfile(
                nonBlankOrDefault(request.topNotes(), "Oud"),
                nonBlankOrDefault(request.heartNotes(), "Amber"),
                nonBlankOrDefault(request.baseNotes(), "Musk")
        );
        BottleVolume volume = new BottleVolume(request.volumeMl() > 0 ? request.volumeMl() : 100);

        PerfumeEntity entity = new PerfumeEntity(
                new PerfumeId(id),
                name,
                request.price(),
                profile,
                volume,
                concentration,
                request.stockQuantity()
        );
        entity.updateDetails(
                name,
                request.price(),
                profile,
                volume,
                concentration,
                request.stockQuantity(),
                request.titleEn(),
                request.titleAr(),
                request.subtitleEn(),
                request.subtitleAr(),
                request.family(),
                request.imageUrl(),
                request.longevity(),
                request.sillage(),
                request.isActive() != null ? request.isActive() : Boolean.TRUE,
                request.bottlePrices()
        );
        PerfumeEntity saved = perfumeRepository.save(entity);
        return ResponseEntity.status(HttpStatus.CREATED).body(JpaPerfumeReadPortAdapter.toReadModel(saved));
    }

    @PutMapping("/{id}")
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @AuditedAdminAction(action = "PERFUME_UPDATE", resource = "perfume")
    @Operation(summary = "Update an existing perfume (Admin only)")
    public ResponseEntity<PerfumeReadModel> updatePerfume(
            @PathVariable String id,
            @Valid @RequestBody PerfumeUpsertRequest request) {
        PerfumeEntity entity = perfumeRepository.findById(new PerfumeId(id))
                .orElseThrow(() -> new DomainException("PERFUME_NOT_FOUND", "Perfume not found"));
        String name = (request.name() != null && !request.name().isBlank())
                ? request.name().trim()
                : request.titleEn().trim();
        Concentration concentration = parseConcentration(request.concentration());
        ScentProfile profile = new ScentProfile(
                nonBlankOrDefault(request.topNotes(), entity.getScentProfile() != null ? entity.getScentProfile().topNotes() : "Oud"),
                nonBlankOrDefault(request.heartNotes(), entity.getScentProfile() != null ? entity.getScentProfile().heartNotes() : "Amber"),
                nonBlankOrDefault(request.baseNotes(), entity.getScentProfile() != null ? entity.getScentProfile().baseNotes() : "Musk")
        );
        BottleVolume volume = new BottleVolume(request.volumeMl() > 0 ? request.volumeMl() : 100);

        entity.updateDetails(
                name,
                request.price(),
                profile,
                volume,
                concentration,
                request.stockQuantity(),
                request.titleEn(),
                request.titleAr(),
                request.subtitleEn(),
                request.subtitleAr(),
                request.family(),
                request.imageUrl(),
                request.longevity(),
                request.sillage(),
                request.isActive(),
                request.bottlePrices()
        );
        PerfumeEntity saved = perfumeRepository.save(entity);
        List<ProductVariantEntity> variants =
                variantRepository.findByPerfumeIdAndIsActiveTrueOrderByPriceJodAsc(saved.getId().value());
        return ResponseEntity.ok(JpaPerfumeReadPortAdapter.toReadModel(saved, variants));
    }

    private Map<String, List<ProductVariantEntity>> loadActiveVariants(List<PerfumeEntity> perfumes) {
        if (perfumes.isEmpty()) {
            return Map.of();
        }
        List<String> ids = perfumes.stream().map(p -> p.getId().value()).toList();
        return variantRepository.findByPerfumeIdInAndIsActiveTrueOrderByPriceJodAsc(ids).stream()
                .collect(Collectors.groupingBy(ProductVariantEntity::getPerfumeId));
    }

    @DeleteMapping("/{id}")
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @AuditedAdminAction(action = "PERFUME_DELETE", resource = "perfume")
    @Operation(summary = "Delete a perfume (Admin only)")
    public ResponseEntity<Void> deletePerfume(@PathVariable String id) {
        PerfumeId perfumeId = new PerfumeId(id);
        if (!perfumeRepository.existsById(perfumeId)) {
            throw new DomainException("PERFUME_NOT_FOUND", "Perfume not found");
        }
        perfumeRepository.deleteById(perfumeId);
        return ResponseEntity.noContent().build();
    }

    private static Concentration parseConcentration(String value) {
        if (value == null || value.isBlank()) {
            return Concentration.EAU_DE_PARFUM;
        }
        try {
            return Concentration.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new DomainException("INVALID_CONCENTRATION", "Unsupported concentration: " + value);
        }
    }

    private static String nonBlankOrDefault(String value, String fallback) {
        return (value == null || value.isBlank()) ? fallback : value.trim();
    }

    public record FamilyDto(String id, String labelEn, String labelAr) {}

    public record FamiliesResponse(List<FamilyDto> families) {}

    public record PerfumeUpsertRequest(
            @Size(max = 255) String name,
            @NotBlank(message = "English title is required") @Size(max = 255) String titleEn,
            @NotBlank(message = "Arabic title is required") @Size(max = 255) String titleAr,
            @Size(max = 500) String subtitleEn,
            @Size(max = 500) String subtitleAr,
            @NotNull(message = "Price is required") @DecimalMin(value = "0.00") BigDecimal price,
            @Size(max = 255) String topNotes,
            @Size(max = 255) String heartNotes,
            @Size(max = 255) String baseNotes,
            @Min(1) int volumeMl,
            @Size(max = 50) String concentration,
            @Min(0) int stockQuantity,
            @Size(max = 100) String family,
            @Size(max = 1024) String imageUrl,
            @Size(max = 100) String longevity,
            @Size(max = 100) String sillage,
            Boolean isActive,
            Map<String, BigDecimal> bottlePrices
    ) {}
}
