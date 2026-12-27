package com.ruml.ecommerce.core.perfume.entity;

import com.ruml.ecommerce.core.perfume.entity.value.BottleVolume;
import com.ruml.ecommerce.core.perfume.entity.value.Concentration;
import com.ruml.ecommerce.core.perfume.entity.value.ScentProfile;
import com.ruml.ecommerce.core.perfume.identity.PerfumeId;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PerfumeEntityTest {

    @Test
    void shouldExposeInitialCatalogAttributes() {
        PerfumeId id = new PerfumeId(UUID.randomUUID().toString());
        PerfumeEntity perfume = new PerfumeEntity(
                id,
                "Oud Ispahan",
                new BigDecimal("250.00"),
                new ScentProfile("Labdanum", "Patchouli", "Oud"),
                new BottleVolume(100),
                Concentration.EAU_DE_PARFUM,
                10
        );

        assertEquals(id, perfume.getId());
        assertEquals("Oud Ispahan", perfume.getName());
        assertEquals(10, perfume.getStockQuantity());
    }
}
