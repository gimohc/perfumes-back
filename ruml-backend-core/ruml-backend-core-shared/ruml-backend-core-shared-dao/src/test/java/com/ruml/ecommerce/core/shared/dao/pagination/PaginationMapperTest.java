package com.ruml.ecommerce.core.shared.dao.pagination;

import com.ruml.ecommerce.core.shared.entity.pagination.PageQuery;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PaginationMapperTest {

    @Test
    void allowsAllowlistedSortFieldAndDirection() {
        PageQuery query = new PageQuery(1, 20, "price", "ASC");
        Pageable pageable = PaginationMapper.toPageable(query, PaginationMapper.PERFUME_SORT_FIELDS);

        assertEquals(1, pageable.getPageNumber());
        assertEquals(20, pageable.getPageSize());
        assertTrue(pageable.getSort().isSorted());
        assertEquals(Sort.Direction.ASC, pageable.getSort().getOrderFor("price").getDirection());
    }

    @Test
    void rejectsDisallowedSortField() {
        PageQuery query = new PageQuery(0, 10, "passwordHash; DROP TABLE users", "DESC");
        assertThrows(IllegalArgumentException.class,
                () -> PaginationMapper.toPageable(query, PaginationMapper.PERFUME_SORT_FIELDS));
        assertThrows(IllegalArgumentException.class,
                () -> PaginationMapper.toPageable(query));
    }

    @Test
    void returnsUnsortedWhenSortByIsBlank() {
        PageQuery query = new PageQuery(0, 10);
        Pageable pageable = PaginationMapper.toPageable(query, PaginationMapper.PERFUME_SORT_FIELDS);
        assertFalse(pageable.getSort().isSorted());
    }
}
