package com.ruml.ecommerce.core.shared.entity.pagination;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PageQueryTest {

    @Test
    void allowsValidBoundsAndNormalizesSortDirection() {
        PageQuery q = new PageQuery(0, PageQuery.MAX_SIZE, "createdAt", "asc");
        assertEquals(0, q.page());
        assertEquals(100, q.size());
        assertEquals("ASC", q.sortDirection());

        PageQuery desc = new PageQuery(2, 10, "price", " desc ");
        assertEquals("DESC", desc.sortDirection());
    }

    @Test
    void rejectsOversizedOrInvalidPageSizeAndDirection() {
        assertThrows(IllegalArgumentException.class, () -> new PageQuery(-1, 10));
        assertThrows(IllegalArgumentException.class, () -> new PageQuery(0, 0));
        assertThrows(IllegalArgumentException.class, () -> new PageQuery(0, 101));
        assertThrows(IllegalArgumentException.class, () -> new PageQuery(0, 10000));
        assertThrows(IllegalArgumentException.class, () -> new PageQuery(0, Integer.MAX_VALUE));
        assertThrows(IllegalArgumentException.class, () -> new PageQuery(0, 10, "name", "SIDEWAYS"));
    }
}
