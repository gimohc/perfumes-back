package com.ruml.ecommerce.presentation.controller.storefront;

import com.ruml.ecommerce.core.auth.dao.jpa.AuthRepository;
import com.ruml.ecommerce.core.auth.identity.AuthId;
import com.ruml.ecommerce.core.order.dao.jpa.OrderRepository;
import com.ruml.ecommerce.core.order.entity.OrderEntity;
import com.ruml.ecommerce.core.order.entity.OrderItem;
import com.ruml.ecommerce.core.order.entity.OrderStatus;
import com.ruml.ecommerce.core.perfume.dao.jpa.PerfumeRepository;
import com.ruml.ecommerce.core.perfume.dao.jpa.ProductVariantRepository;
import com.ruml.ecommerce.core.perfume.entity.PerfumeEntity;
import com.ruml.ecommerce.core.perfume.entity.ProductVariantEntity;
import com.ruml.ecommerce.core.perfume.identity.PerfumeId;
import com.ruml.ecommerce.core.shared.dao.pagination.PaginationMapper;
import com.ruml.ecommerce.core.shared.entity.pagination.PageQuery;
import com.ruml.ecommerce.core.shared.entity.pagination.PageResult;
import com.ruml.ecommerce.core.shared.exception.DomainException;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContext;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContextHolder;
import com.ruml.ecommerce.core.storefront.dao.ReviewRepository;
import com.ruml.ecommerce.core.storefront.entity.ReviewEntity;
import com.ruml.ecommerce.presentation.controller.shared.AuditedAdminAction;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Autowired;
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
@RequestMapping("/api")
public class ReviewController {

    private static final Set<String> SORT_FIELDS = Set.of("id", "rating", "status", "createdAt");
    public static final String STATUS_PENDING_MODERATION = "PENDING_MODERATION";
    public static final String STATUS_APPROVED = "APPROVED";
    public static final String STATUS_REJECTED = "REJECTED";

    private final ReviewRepository repository;
    private final OrderRepository orderRepository;
    private final PerfumeRepository perfumeRepository;
    private final ProductVariantRepository variantRepository;
    private final AuthRepository authRepository;

    @Autowired
    public ReviewController(
            ReviewRepository repository,
            OrderRepository orderRepository,
            PerfumeRepository perfumeRepository,
            ProductVariantRepository variantRepository,
            AuthRepository authRepository) {
        this.repository = repository;
        this.orderRepository = orderRepository;
        this.perfumeRepository = perfumeRepository;
        this.variantRepository = variantRepository;
        this.authRepository = authRepository;
    }

    @GetMapping("/reviews")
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
                : STATUS_APPROVED;
        String effectivePerfumeId = (perfumeId == null || perfumeId.isBlank()) ? null : perfumeId.trim();
        Page<ReviewEntity> result = repository.search(effectivePerfumeId, effectiveStatus, pageable);
        return ResponseEntity.ok(PaginationMapper.toPageResult(result, ReviewDto::from));
    }

    @GetMapping("/perfumes/{id}/reviews")
    @Transactional(readOnly = true)
    @Operation(summary = "List approved reviews for a perfume")
    public ResponseEntity<PageResult<ReviewDto>> listForPerfume(
            @PathVariable String id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDirection) {
        PageQuery query = new PageQuery(page, size, sortBy, sortDirection);
        Pageable pageable = PaginationMapper.toPageable(query, SORT_FIELDS);
        Page<ReviewEntity> result = repository.search(id.trim(), STATUS_APPROVED, pageable);
        return ResponseEntity.ok(PaginationMapper.toPageResult(result, ReviewDto::from));
    }

    @GetMapping("/reviews/{id}")
    @Transactional(readOnly = true)
    @Operation(summary = "Get review by ID")
    public ResponseEntity<ReviewDto> getById(@PathVariable String id) {
        ReviewEntity entity = repository.findById(id)
                .orElseThrow(() -> new DomainException("REVIEW_NOT_FOUND", "Review not found"));
        RequesterContext ctx = RequesterContextHolder.getContext();
        boolean isAdmin = ctx != null && ctx.isAdmin();
        if (!STATUS_APPROVED.equalsIgnoreCase(entity.getStatus()) && !isAdmin) {
            throw new DomainException("REVIEW_NOT_FOUND", "Review not found");
        }
        return ResponseEntity.ok(ReviewDto.from(entity));
    }

    @PostMapping("/reviews")
    @Transactional
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Submit a new review (starts as PENDING_MODERATION unless admin; verifiedBuyer enforced server-side)")
    public ResponseEntity<ReviewDto> create(@Valid @RequestBody CreateReviewRequest req) {
        return createReviewInternal(req.perfumeId(), req);
    }

    @PostMapping("/perfumes/{id}/reviews")
    @Transactional
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Submit a verified-buyer review for a perfume (starts as PENDING_MODERATION)")
    public ResponseEntity<ReviewDto> createForPerfume(
            @PathVariable String id,
            @Valid @RequestBody CreateReviewRequest req) {
        if (!perfumeRepository.existsById(new PerfumeId(id.trim()))) {
            throw new DomainException("PERFUME_NOT_FOUND", "Perfume not found: " + id);
        }
        return createReviewInternal(id.trim(), req);
    }

    @PutMapping("/reviews/{id}")
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @AuditedAdminAction(action = "REVIEW_MODERATE", resource = "review")
    @Operation(summary = "Moderate/update review (Admin only)")
    public ResponseEntity<ReviewDto> update(@PathVariable String id, @Valid @RequestBody ModerateReviewRequest req) {
        return moderateInternal(id, req);
    }

    @PatchMapping("/reviews/{id}")
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @AuditedAdminAction(action = "REVIEW_MODERATE", resource = "review")
    @Operation(summary = "Moderate review status (Admin only)")
    public ResponseEntity<ReviewDto> patch(@PathVariable String id, @Valid @RequestBody ModerateReviewRequest req) {
        return moderateInternal(id, req);
    }

    @PatchMapping("/admin/reviews/{id}/moderate")
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @AuditedAdminAction(action = "REVIEW_MODERATE", resource = "review")
    @Operation(summary = "Approve or reject a review and refresh perfume rating aggregates (Admin only)")
    public ResponseEntity<ReviewDto> moderate(
            @PathVariable String id,
            @Valid @RequestBody ModerateReviewRequest req) {
        return moderateInternal(id, req);
    }

    @DeleteMapping("/reviews/{id}")
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @AuditedAdminAction(action = "REVIEW_DELETE", resource = "review")
    @Operation(summary = "Delete review (Admin only)")
    public ResponseEntity<Void> delete(@PathVariable String id) {
        ReviewEntity entity = repository.findById(id)
                .orElseThrow(() -> new DomainException("REVIEW_NOT_FOUND", "Review not found"));
        String perfumeId = entity.getPerfumeId();
        repository.deleteById(id);
        if (perfumeId != null && !perfumeId.isBlank()) {
            recalculatePerfumeRating(perfumeId);
        }
        return ResponseEntity.noContent().build();
    }

    private ResponseEntity<ReviewDto> createReviewInternal(String rawPerfumeId, CreateReviewRequest req) {
        RequesterContext ctx = RequesterContextHolder.getContext();
        boolean isAdmin = ctx != null && ctx.isAdmin();
        String userId = (ctx != null && ctx.userId() != null && !ctx.userId().isBlank()) ? ctx.userId() : null;
        String perfumeId = (rawPerfumeId == null || rawPerfumeId.isBlank()) ? null : rawPerfumeId.trim();

        if (userId != null && perfumeId != null && repository.existsByUserIdAndPerfumeId(userId, perfumeId)) {
            throw new DomainException("DUPLICATE_REVIEW", "You have already submitted a review for this perfume.");
        }

        // Never trust client-supplied verified flags for non-admins; derive strictly from DELIVERED orders.
        boolean verifiedBuyer = isAdmin
                ? Boolean.TRUE.equals(req.verified())
                : hasDeliveredOrderForPerfume(userId, perfumeId);

        String initialStatus = isAdmin && req.status() != null && !req.status().isBlank()
                ? req.status().trim().toUpperCase(Locale.ROOT)
                : STATUS_PENDING_MODERATION;

        String authorName = req.authorName();
        if ((authorName == null || authorName.isBlank()) && userId != null) {
            authorName = authRepository.findById(new AuthId(userId))
                    .map(u -> (u.getName() != null && !u.getName().isBlank()) ? u.getName() : "Verified Customer")
                    .orElse("Customer");
        }

        ReviewEntity entity = new ReviewEntity(
                UUID.randomUUID().toString(),
                perfumeId,
                userId,
                authorName,
                req.authorAr(),
                req.governorateEn(),
                req.governorateAr(),
                req.rating(),
                req.commentEn(),
                req.commentAr(),
                req.signatureBlend(),
                verifiedBuyer,
                initialStatus
        );
        ReviewEntity saved = repository.save(entity);
        if (STATUS_APPROVED.equalsIgnoreCase(saved.getStatus()) && perfumeId != null) {
            recalculatePerfumeRating(perfumeId);
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(ReviewDto.from(saved));
    }

    private ResponseEntity<ReviewDto> moderateInternal(String id, ModerateReviewRequest req) {
        ReviewEntity entity = repository.findById(id)
                .orElseThrow(() -> new DomainException("REVIEW_NOT_FOUND", "Review not found"));

        String resolvedStatus = resolveModerationStatus(req);
        // Never let moderation forge verifiedBuyer unless explicitly supplied by admin
        entity.moderate(
                resolvedStatus,
                req.verified(),
                req.rating(),
                req.commentEn(),
                req.commentAr());
        ReviewEntity saved = repository.save(entity);

        if (saved.getPerfumeId() != null && !saved.getPerfumeId().isBlank()) {
            recalculatePerfumeRating(saved.getPerfumeId());
        }
        return ResponseEntity.ok(ReviewDto.from(saved));
    }

    private String resolveModerationStatus(ModerateReviewRequest req) {
        if (req.action() != null && !req.action().isBlank()) {
            return switch (req.action().trim().toUpperCase(Locale.ROOT)) {
                case "APPROVE", "APPROVED" -> STATUS_APPROVED;
                case "REJECT", "REJECTED" -> STATUS_REJECTED;
                default -> throw new DomainException(
                        "INVALID_MODERATION_ACTION",
                        "Unsupported moderation action: " + req.action() + " (expected APPROVE or REJECT)");
            };
        }
        if (req.status() != null && !req.status().isBlank()) {
            return switch (req.status().trim().toUpperCase(Locale.ROOT)) {
                case "APPROVE", "APPROVED" -> STATUS_APPROVED;
                case "REJECT", "REJECTED" -> STATUS_REJECTED;
                case "PENDING_MODERATION" -> STATUS_PENDING_MODERATION;
                default -> throw new DomainException(
                        "INVALID_MODERATION_ACTION",
                        "Unsupported review status: " + req.status()
                                + " (expected PENDING_MODERATION, APPROVED, or REJECTED)");
            };
        }
        return null;
    }

    private boolean hasDeliveredOrderForPerfume(String userId, String perfumeId) {
        if (userId == null || perfumeId == null) {
            return false;
        }
        List<OrderEntity> orders = orderRepository.findByCustomerIdOrderByCreatedAtDesc(userId);
        if (orders == null || orders.isEmpty()) {
            return false;
        }
        Set<String> variantIdsForPerfume = variantRepository
                .findByPerfumeIdAndIsActiveTrueOrderByPriceJodAsc(perfumeId).stream()
                .map(ProductVariantEntity::getId)
                .collect(Collectors.toSet());

        for (OrderEntity order : orders) {
            if (order.getStatus() != OrderStatus.DELIVERED || order.getItems() == null) {
                continue;
            }
            for (OrderItem item : order.getItems()) {
                if (perfumeId.equals(item.getPerfumeId())) {
                    return true;
                }
                if (item.getVariantId() != null && variantIdsForPerfume.contains(item.getVariantId())) {
                    return true;
                }
            }
        }
        return false;
    }

    private void recalculatePerfumeRating(String perfumeId) {
        PerfumeEntity perfume = perfumeRepository.findById(new PerfumeId(perfumeId)).orElse(null);
        if (perfume == null) {
            return;
        }
        List<ReviewEntity> approved = repository.findByPerfumeIdAndStatusIgnoreCase(perfumeId, STATUS_APPROVED);
        int count = approved.size();
        BigDecimal avg = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        if (count > 0) {
            int sum = approved.stream().mapToInt(ReviewEntity::getRating).sum();
            avg = BigDecimal.valueOf(sum)
                    .divide(BigDecimal.valueOf(count), 2, RoundingMode.HALF_UP);
        }
        perfume.updateRatingStats(avg, count);
        perfumeRepository.save(perfume);
    }

    public record ReviewDto(
            String id, String perfumeId, String authorName, String authorAr,
            String governorateEn, String governorateAr, int rating,
            String commentEn, String commentAr, String signatureBlend,
            boolean verified, boolean verifiedBuyer, String status, Instant createdAt
    ) {
        static ReviewDto from(ReviewEntity e) {
            return new ReviewDto(e.getId(), e.getPerfumeId(), e.getAuthorName(), e.getAuthorAr(),
                    e.getGovernorateEn(), e.getGovernorateAr(), e.getRating(),
                    e.getCommentEn(), e.getCommentAr(), e.getSignatureBlend(),
                    e.isVerified(), e.isVerified(), e.getStatus(), e.getCreatedAt());
        }
    }

    public record CreateReviewRequest(
            @Size(max = 255) String perfumeId,
            @Size(max = 255) String authorName,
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
            @Size(max = 50) String action,
            @Size(max = 50) String status,
            Boolean verified,
            @Min(1) @Max(5) Integer rating,
            @Size(max = 5000) String commentEn,
            @Size(max = 5000) String commentAr
    ) {
        public ModerateReviewRequest(
                String status, Boolean verified, Integer rating, String commentEn, String commentAr) {
            this(null, status, verified, rating, commentEn, commentAr);
        }
    }
}
