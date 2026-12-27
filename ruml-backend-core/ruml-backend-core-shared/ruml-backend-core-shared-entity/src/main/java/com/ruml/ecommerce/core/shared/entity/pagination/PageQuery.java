package com.ruml.ecommerce.core.shared.entity.pagination;

public record PageQuery(int page, int size, String sortBy, String sortDirection) {
    public PageQuery {
        if (page < 0) {
            throw new IllegalArgumentException("Page index must not be less than zero");
        }
        if (size < 1) {
            throw new IllegalArgumentException("Page size must not be less than one");
        }
    }

    public PageQuery(int page, int size) {
        this(page, size, null, null);
    }
}
