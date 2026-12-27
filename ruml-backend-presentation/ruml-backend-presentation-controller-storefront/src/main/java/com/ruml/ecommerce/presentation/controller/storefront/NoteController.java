package com.ruml.ecommerce.presentation.controller.storefront;

import com.ruml.ecommerce.core.shared.dao.pagination.PaginationMapper;
import com.ruml.ecommerce.core.shared.entity.pagination.PageQuery;
import com.ruml.ecommerce.core.shared.entity.pagination.PageResult;
import com.ruml.ecommerce.core.shared.exception.DomainException;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContext;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContextHolder;
import com.ruml.ecommerce.core.storefront.dao.ScentNoteRepository;
import com.ruml.ecommerce.core.storefront.entity.ScentNoteEntity;
import com.ruml.ecommerce.presentation.controller.shared.AuditedAdminAction;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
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
@Tag(name = "Notes", description = "Scent notes catalog API")
@RequestMapping("/api/notes")
public class NoteController {

    private static final Set<String> SORT_FIELDS = Set.of("id", "nameEn", "category", "family", "intensity", "createdAt");

    private final ScentNoteRepository repository;

    public NoteController(ScentNoteRepository repository) {
        this.repository = repository;
    }

    @GetMapping
    @Transactional(readOnly = true)
    @Operation(summary = "List scent notes (paginated, filterable by category/family)")
    public ResponseEntity<PageResult<NoteDto>> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDirection,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String family,
            @RequestParam(defaultValue = "false") boolean admin) {
        PageQuery query = new PageQuery(page, size, sortBy, sortDirection);
        Pageable pageable = PaginationMapper.toPageable(query, SORT_FIELDS);
        RequesterContext ctx = RequesterContextHolder.getContext();
        boolean includeInactive = admin && ctx != null && ctx.isAdmin();
        Page<ScentNoteEntity> result = repository.search(
                blankToNull(category), blankToNull(family), includeInactive, pageable);
        return ResponseEntity.ok(PaginationMapper.toPageResult(result, NoteDto::from));
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    @Operation(summary = "Get scent note by ID")
    public ResponseEntity<NoteDto> getById(@PathVariable String id) {
        ScentNoteEntity entity = repository.findById(id)
                .orElseThrow(() -> new DomainException("NOTE_NOT_FOUND", "Scent note not found"));
        return ResponseEntity.ok(NoteDto.from(entity));
    }

    @PostMapping
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @AuditedAdminAction(action = "NOTE_CREATE", resource = "scent_note")
    @Operation(summary = "Create scent note (Admin only)")
    public ResponseEntity<NoteDto> create(@Valid @RequestBody NoteRequest req) {
        ScentNoteEntity entity = new ScentNoteEntity(
                UUID.randomUUID().toString(),
                req.nameEn(), req.nameAr(), req.category(), req.family(),
                req.descriptionEn(), req.descriptionAr(),
                req.intensity() != null ? req.intensity() : 5,
                req.warmth() != null ? req.warmth() : 5,
                req.sweetness() != null ? req.sweetness() : 5,
                req.longevity() != null ? req.longevity() : 5,
                req.imageUrl(),
                req.isActive() != null ? req.isActive() : true
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(NoteDto.from(repository.save(entity)));
    }

    @PutMapping("/{id}")
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @AuditedAdminAction(action = "NOTE_UPDATE", resource = "scent_note")
    @Operation(summary = "Update scent note (Admin only)")
    public ResponseEntity<NoteDto> update(@PathVariable String id, @Valid @RequestBody NoteRequest req) {
        ScentNoteEntity entity = repository.findById(id)
                .orElseThrow(() -> new DomainException("NOTE_NOT_FOUND", "Scent note not found"));
        entity.update(req.nameEn(), req.nameAr(), req.category(), req.family(),
                req.descriptionEn(), req.descriptionAr(), req.intensity(), req.warmth(),
                req.sweetness(), req.longevity(), req.imageUrl(), req.isActive());
        return ResponseEntity.ok(NoteDto.from(repository.save(entity)));
    }

    @DeleteMapping("/{id}")
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @AuditedAdminAction(action = "NOTE_DELETE", resource = "scent_note")
    @Operation(summary = "Delete scent note (Admin only)")
    public ResponseEntity<Void> delete(@PathVariable String id) {
        if (!repository.existsById(id)) {
            throw new DomainException("NOTE_NOT_FOUND", "Scent note not found");
        }
        repository.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    private static String blankToNull(String s) {
        return (s == null || s.isBlank()) ? null : s.trim();
    }

    public record NoteDto(
            String id, String nameEn, String nameAr, String category, String family,
            String descriptionEn, String descriptionAr, int intensity, int warmth,
            int sweetness, int longevity, String imageUrl, boolean isActive
    ) {
        static NoteDto from(ScentNoteEntity e) {
            return new NoteDto(e.getId(), e.getNameEn(), e.getNameAr(), e.getCategory(), e.getFamily(),
                    e.getDescriptionEn(), e.getDescriptionAr(), e.getIntensity(), e.getWarmth(),
                    e.getSweetness(), e.getLongevity(), e.getImageUrl(), e.isActive());
        }
    }

    public record NoteRequest(
            @NotBlank @Size(max = 255) String nameEn,
            @NotBlank @Size(max = 255) String nameAr,
            @NotBlank @Size(max = 50) String category,
            @NotBlank @Size(max = 100) String family,
            @Size(max = 2000) String descriptionEn,
            @Size(max = 2000) String descriptionAr,
            @Min(1) @Max(10) Integer intensity,
            @Min(1) @Max(10) Integer warmth,
            @Min(1) @Max(10) Integer sweetness,
            @Min(1) @Max(10) Integer longevity,
            @Size(max = 1024) String imageUrl,
            Boolean isActive
    ) {}
}
