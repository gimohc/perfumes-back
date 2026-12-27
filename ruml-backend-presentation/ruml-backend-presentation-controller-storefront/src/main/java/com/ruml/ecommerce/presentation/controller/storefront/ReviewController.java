package com.ruml.ecommerce.presentation.controller.storefront;

import com.ruml.ecommerce.core.shared.dao.pagination.PaginationMapper;
import com.ruml.ecommerce.core.shared.entity.pagination.PageQuery;
import com.ruml.ecommerce.core.shared.entity.pagination.PageResult;
import com.ruml.ecommerce.core.shared.exception.DomainException;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContext;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContextHolder;
import com.ruml.ecommerce.core.storefront.dao.ReviewRepository;
import com.ruml.ecommerce.core.storefront.entity.ReviewEntity;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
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
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Reviews", description = "Customer reviews & moderation API")
@RequestMapping("/api/reviews")
public class ReviewController {

    private static final Set<String> SORT_FIELDS = Set.of("id", "rating", "status", "createdAt");

    private final ReviewRepository repository;

    public ReviewController(ReviewRepository repository) {
        this.repository = repository;
    }

    @GetMapping
    @Transactional(readOnly = true)
    @Operation(summary = "List reviews (paginated; non-admins only see APPROVED)")
    public ResponseEntity<PageResult<ReviewDto>> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDirection,
            @RequestParam(required = false) String perfumeId,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "false") boolean admin) {
        PageQuery query = new PageQuery(page, size, sortBy, sortDirection);
        Pageable pageable = PaginationMapper.toPageable(query, SORT_FIELDS);
        RequesterContext ctx = RequesterContextHolder.getContext();
        boolean isAdmin = admin && ctx != null && ctx.isAdmin();
        String effectiveStatus = isAdmin
                ? (status == null || status.isBlank() ? null : status.trim())
                : "APPROVED";
        String effectivePerfumeId = (perfumeId == null || perfumeId.isBlank()) ? null : perfumeId.trim();
        Page<ReviewEntity> result = repository.search(effectivePerfumeId, effectiveStatus, pageable);
        return ResponseEntity.ok(PaginationMapper.toPageResult(result, ReviewDto::from));
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    @Operation(summary = "Get review by ID")
    public ResponseEntity<ReviewDto> getById(@PathVariable String id) {
        ReviewEntity entity = repository.findById(id)
                .orElseThrow(() -> new DomainException("REVIEW_NOT_FOUND", "Review not found"));
        return ResponseEntity.ok(ReviewDto.from(entity));
    }

    @PostMapping
    @Transactional
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Submit a new review (starts as PENDING for moderation unless admin)")
    public ResponseEntity<ReviewDto> create(@Valid @RequestBody CreateReviewRequest req) {
        RequesterContext ctx = RequesterContextHolder.getContext();
        boolean isAdmin = ctx != null && ctx.isAdmin();
        String initialStatus = isAdmin && req.status() != null && !req.status().isBlank()
                ? req.status().trim().toUpperCase()
                : "PENDING";
        ReviewEntity entity = new ReviewEntity(
                UUID.randomUUID().toString(),
                req.perfumeId(),
                req.authorName(),
                req.authorAr(),
                req.governorateEn(),
                req.governorateAr(),
                req.rating(),
                req.commentEn(),
                req.commentAr(),
                req.signatureBlend(),
                isAdmin && Boolean.TRUE.equals(req.verified()),
                initialStatus
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(ReviewDto.from(repository.save(entity)));
    }

    @PutMapping("/{id}")
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @Operation(summary = "Moderate/update review (Admin only)")
    public ResponseEntity<ReviewDto> update(@PathVariable String id, @Valid @RequestBody ModerateReviewRequest req) {
        return moderateInternal(id, req);
    }

    @PatchMapping("/{id}")
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @Operation(summary = "Moderate review status (Admin only)")
    public ResponseEntity<ReviewDto> patch(@PathVariable String id, @Valid @RequestBody ModerateReviewRequest req) {
        return moderateInternal(id, req);
    }

    @DeleteMapping("/{id}")
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @Operation(summary = "Delete review (Admin only)")
    public ResponseEntity<Void> delete(@PathVariable String id) {
        if (!repository.existsById(id)) {
            throw new DomainException("REVIEW_NOT_FOUND", "Review not found");
        }
        repository.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    private ResponseEntity<ReviewDto> moderateInternal(String id, ModerateReviewRequest req) {
        ReviewEntity entity = repository.findById(id)
                .orElseThrow(() -> new DomainException("REVIEW_NOT_FOUND", "Review not found"));
        entity.moderate(
                req.status() != null ? req.status().trim().toUpperCase() : null,
                req.verified(), req.rating(), req.commentEn(), req.commentAr());
        return ResponseEntity.ok(ReviewDto.from(repository.save(entity)));
    }

    public record ReviewDto(
            String id, String perfumeId, String authorName, String authorAr,
            String governorateEn, String governorateAr, int rating,
            String commentEn, String commentAr, String signatureBlend,
            boolean verified, String status, Instant createdAt
    ) {
        static ReviewDto from(ReviewEntity e) {
            return new ReviewDto(e.getId(), e.getPerfumeId(), e.getAuthorName(), e.getAuthorAr(),
                    e.getGovernorateEn(), e.getGovernorateAr(), e.getRating(),
                    e.getCommentEn(), e.getCommentAr(), e.getSignatureBlend(),
                    e.isVerified(), e.getStatus(), e.getCreatedAt());
        }
    }

    public record CreateReviewRequest(
            @Size(max = 255) String perfumeId,
            @NotBlank @Size(max = 255) String authorName,
            @Size(max = 255) String authorAr,
            @Size(max = 255) String governorateEn,
            @Size(max = 255) String governorateAr,
            @Min(1) @Max(5) int rating,
            @NotBlank @Size(max = 5000) String commentEn,
            @Size(max = 5000) String commentAr,
            @Size(max = 255) String signatureBlend,
            Boolean verified,
            @Size(max = 50) String status
    ) {}

    public record ModerateReviewRequest(
            @Size(max = 50) String status,
            Boolean verified,
            @Min(1) @Max(5) Integer rating,
            @Size(max = 5000) String commentEn,
            @Size(max = 5000) String commentAr
    ) {}
}
