package com.ruml.ecommerce.core.shared.entity.pagination;

import java.util.Locale;
import java.util.Set;

public record PageQuery(int page, int size, String sortBy, String sortDirection) {
    public static final int MAX_SIZE = 100;
    private static final Set<String> ALLOWED_DIRECTIONS = Set.of("ASC", "DESC");

    public PageQuery {
        if (page < 0) {
            throw new IllegalArgumentException("Page index must not be less than zero");
        }
        if (size < 1) {
            throw new IllegalArgumentException("Page size must not be less than one");
        }
        if (size > MAX_SIZE) {
            throw new IllegalArgumentException("Page size must not exceed " + MAX_SIZE);
        }
        if (sortDirection != null) {
            String normalized = sortDirection.trim().toUpperCase(Locale.ROOT);
            if (!ALLOWED_DIRECTIONS.contains(normalized)) {
                throw new IllegalArgumentException("Sort direction must be ASC or DESC");
            }
            sortDirection = normalized;
        }
    }

    public PageQuery(int page, int size) {
        this(page, size, null, null);
    }
}
