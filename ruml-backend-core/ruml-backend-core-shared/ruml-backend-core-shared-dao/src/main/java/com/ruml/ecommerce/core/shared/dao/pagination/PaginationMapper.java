package com.ruml.ecommerce.core.shared.dao.pagination;

import com.ruml.ecommerce.core.shared.entity.pagination.PageQuery;
import com.ruml.ecommerce.core.shared.entity.pagination.PageResult;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

public class PaginationMapper {

    public static final Set<String> PERFUME_SORT_FIELDS = Set.of("id", "name", "price", "stockQuantity", "createdAt");
    public static final Set<String> ORDER_SORT_FIELDS = Set.of("id", "status", "total", "createdAt");
    public static final Set<String> AUDIT_SORT_FIELDS = Set.of("id", "adminId", "adminEmail", "action", "resource", "resourceId", "timestamp");
    public static final Set<String> MESSAGE_SORT_FIELDS = Set.of("id", "senderEmail", "subject", "replied", "createdAt");
    public static final Set<String> INVOICE_SORT_FIELDS = Set.of("id", "status", "customerEmail", "companyName", "createdAt");

    private PaginationMapper() {}

    public static Pageable toPageable(PageQuery query) {
        return toPageable(query, Set.of());
    }

    public static Pageable toPageable(PageQuery query, Set<String> allowedSortFields) {
        if (query == null) {
            return Pageable.unpaged();
        }
        if (query.sortBy() == null || query.sortBy().isBlank()) {
            return PageRequest.of(query.page(), query.size());
        }
        String sortBy = query.sortBy().trim();
        if (allowedSortFields == null || !allowedSortFields.contains(sortBy)) {
            throw new IllegalArgumentException("Invalid sort field: " + sortBy);
        }
        Sort.Direction direction = "ASC".equalsIgnoreCase(query.sortDirection())
                ? Sort.Direction.ASC
                : Sort.Direction.DESC;
        return PageRequest.of(query.page(), query.size(), Sort.by(direction, sortBy));
    }

    public static <T> PageResult<T> toPageResult(Page<T> page) {
        return new PageResult<>(
                page.getContent(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.isFirst(),
                page.isLast()
        );
    }

    public static <T, R> PageResult<R> toPageResult(Page<T> page, Function<T, R> mapper) {
        List<R> mappedContent = page.getContent().stream()
                .map(mapper)
                .collect(Collectors.toList());

        return new PageResult<>(
                mappedContent,
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.isFirst(),
                page.isLast()
        );
    }
}
