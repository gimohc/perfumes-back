package com.ruml.ecommerce.presentation.controller.storefront;

import com.ruml.ecommerce.core.shared.entity.pagination.PageResult;
import com.ruml.ecommerce.core.shared.exception.DomainException;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContext;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContextHolder;
import com.ruml.ecommerce.core.storefront.dao.OfferRepository;
import com.ruml.ecommerce.core.storefront.entity.OfferEntity;
import com.ruml.ecommerce.presentation.controller.storefront.OfferController.OfferDto;
import com.ruml.ecommerce.presentation.controller.storefront.OfferController.OfferRequest;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OfferPromoControllerTest {

    @Mock
    private OfferRepository repository;

    @AfterEach
    void tearDown() {
        RequesterContextHolder.clearContext();
    }

    private static OfferEntity sampleOffer(String id, boolean active) {
        return new OfferEntity(
                id, "Duo Bundle", "عرض الثنائي", "Save 20%", "وفر 20%",
                new BigDecimal("95.00"), new BigDecimal("120.00"), new BigDecimal("25.00"),
                "/images/duo.png", List.of("Free gift box"), List.of("علبة هدية"), active);
    }

    @Test
    void publicListOnlyQueriesActivePromoOffers() {
        OfferEntity activeOffer = sampleOffer("offer-1", true);
        when(repository.findByIsActiveTrue(any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(activeOffer)));

        OfferController controller = new OfferController(repository);
        ResponseEntity<PageResult<OfferDto>> res = controller.list(0, 20, "createdAt", "DESC", true);

        assertEquals(HttpStatus.OK, res.getStatusCode());
        assertEquals(1, res.getBody().content().size());
        verify(repository).findByIsActiveTrue(any(Pageable.class));
    }

    @Test
    void adminListIncludesInactiveOffers() {
        RequesterContextHolder.setContext(new RequesterContext("admin-1", Set.of("ROLE_ADMIN"), Locale.ENGLISH));
        when(repository.findAll(any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(sampleOffer("offer-2", false))));

        OfferController controller = new OfferController(repository);
        ResponseEntity<PageResult<OfferDto>> res = controller.list(0, 20, "createdAt", "DESC", true);

        assertEquals(HttpStatus.OK, res.getStatusCode());
        assertEquals(1, res.getBody().content().size());
        verify(repository).findAll(any(Pageable.class));
    }

    @Test
    void createUpdateAndDeletePromoOfferWork() {
        when(repository.save(any(OfferEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        OfferController controller = new OfferController(repository);

        OfferRequest req = new OfferRequest(
                "Eid Special", "عرض العيد", "Limited time", "لفترة محدودة",
                new BigDecimal("85.00"), new BigDecimal("110.00"), new BigDecimal("25.00"),
                null, List.of("Gift wrap"), List.of("تغليف"), true);
        ResponseEntity<OfferDto> created = controller.create(req);
        assertEquals(HttpStatus.CREATED, created.getStatusCode());
        assertEquals(0, new BigDecimal("85.00").compareTo(created.getBody().price()));

        OfferEntity existing = sampleOffer("offer-9", true);
        when(repository.findById("offer-9")).thenReturn(Optional.of(existing));
        ResponseEntity<OfferDto> updated = controller.update("offer-9", req);
        assertEquals(HttpStatus.OK, updated.getStatusCode());
        assertEquals("Eid Special", updated.getBody().titleEn());

        when(repository.existsById("offer-9")).thenReturn(true);
        assertEquals(HttpStatus.NO_CONTENT, controller.delete("offer-9").getStatusCode());
        verify(repository).deleteById("offer-9");
    }

    @Test
    void getByIdThrowsWhenPromoOfferMissing() {
        when(repository.findById("missing")).thenReturn(Optional.empty());
        OfferController controller = new OfferController(repository);

        DomainException ex = assertThrows(DomainException.class, () -> controller.getById("missing"));
        assertEquals("OFFER_NOT_FOUND", ex.getCode());
    }
}
