package com.ruml.ecommerce.presentation.controller.storefront;

import com.ruml.ecommerce.core.auth.dao.jpa.AuthRepository;
import com.ruml.ecommerce.core.auth.entity.AuthEntity;
import com.ruml.ecommerce.core.auth.identity.AuthId;
import com.ruml.ecommerce.core.order.dao.jpa.OrderRepository;
import com.ruml.ecommerce.core.order.entity.OrderEntity;
import com.ruml.ecommerce.core.order.entity.OrderItem;
import com.ruml.ecommerce.core.order.identity.OrderId;
import com.ruml.ecommerce.core.perfume.dao.jpa.PerfumeRepository;
import com.ruml.ecommerce.core.perfume.dao.jpa.ProductVariantRepository;
import com.ruml.ecommerce.core.perfume.entity.PerfumeEntity;
import com.ruml.ecommerce.core.perfume.entity.value.BottleVolume;
import com.ruml.ecommerce.core.perfume.entity.value.Concentration;
import com.ruml.ecommerce.core.perfume.entity.value.ScentProfile;
import com.ruml.ecommerce.core.perfume.identity.PerfumeId;
import com.ruml.ecommerce.core.shared.entity.pagination.PageResult;
import com.ruml.ecommerce.core.shared.exception.DomainException;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContext;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContextHolder;
import com.ruml.ecommerce.core.storefront.dao.ReviewRepository;
import com.ruml.ecommerce.core.storefront.entity.ReviewEntity;
import com.ruml.ecommerce.presentation.controller.storefront.ReviewController.CreateReviewRequest;
import com.ruml.ecommerce.presentation.controller.storefront.ReviewController.ModerateReviewRequest;
import com.ruml.ecommerce.presentation.controller.storefront.ReviewController.ReviewDto;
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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReviewControllerTest {

    @Mock
    private ReviewRepository repository;

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private PerfumeRepository perfumeRepository;

    @Mock
    private ProductVariantRepository variantRepository;

    @Mock
    private AuthRepository authRepository;

    private ReviewController controller() {
        return new ReviewController(repository, orderRepository, perfumeRepository, variantRepository, authRepository);
    }

    @AfterEach
    void tearDown() {
        RequesterContextHolder.clearContext();
    }

    @Test
    void publicListForcesApprovedStatusEvenWhenAdminFlagTrue() {
        ReviewEntity approved = new ReviewEntity(
                "r-1", "p-1", "Layla", "ليلى", "Amman", "عمّان", 5,
                "Amazing scent", "عطر رائع", "Oud", true, "APPROVED");
        when(repository.search(eq("p-1"), eq("APPROVED"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(approved)));

        ResponseEntity<PageResult<ReviewDto>> res =
                controller().list(0, 20, "createdAt", "DESC", "p-1", "PENDING_MODERATION", true);

        assertEquals(HttpStatus.OK, res.getStatusCode());
        assertEquals(1, res.getBody().content().size());
        verify(repository).search(eq("p-1"), eq("APPROVED"), any(Pageable.class));
    }

    @Test
    void adminListCanInspectAllStatuses() {
        RequesterContextHolder.setContext(new RequesterContext("admin-1", Set.of("ROLE_ADMIN"), Locale.ENGLISH));
        when(repository.search(isNull(), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        controller().list(0, 20, "createdAt", "DESC", null, null, true);

        verify(repository).search(isNull(), isNull(), any(Pageable.class));
    }

    @Test
    void customerWithoutDeliveredOrderIsNotVerifiedBuyerEvenIfFlagSpoofed() {
        RequesterContextHolder.setContext(new RequesterContext("buyer-1", Set.of("ROLE_CUSTOMER"), Locale.ENGLISH));
        when(repository.existsByUserIdAndPerfumeId("buyer-1", "p-1")).thenReturn(false);
        when(orderRepository.findByCustomerIdOrderByCreatedAtDesc("buyer-1")).thenReturn(List.of());
        when(repository.save(any(ReviewEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        CreateReviewRequest req = new CreateReviewRequest(
                "p-1", "Tariq", null, "Amman", null, 5, "Great!", null, null, true, "APPROVED");
        ResponseEntity<ReviewDto> res = controller().create(req);

        assertEquals(HttpStatus.CREATED, res.getStatusCode());
        assertEquals("PENDING_MODERATION", res.getBody().status());
        assertFalse(res.getBody().verified());
        assertFalse(res.getBody().verifiedBuyer());
    }

    @Test
    void customerWithDeliveredOrderReceivesVerifiedBuyerTrueOnPerfumeEndpoint() {
        RequesterContextHolder.setContext(new RequesterContext("buyer-2", Set.of("ROLE_CUSTOMER"), Locale.ENGLISH));
        OrderEntity delivered = new OrderEntity(
                new OrderId("ord-1"), "buyer-2",
                List.of(new OrderItem("p-1", 1, new BigDecimal("85.00"))),
                new BigDecimal("0.16"));
        delivered.markPaid();
        delivered.startProcessing();
        delivered.ship("Aramex", "TRK-1");
        delivered.deliver();

        when(perfumeRepository.existsById(new PerfumeId("p-1"))).thenReturn(true);
        when(repository.existsByUserIdAndPerfumeId("buyer-2", "p-1")).thenReturn(false);
        when(orderRepository.findByCustomerIdOrderByCreatedAtDesc("buyer-2")).thenReturn(List.of(delivered));
        when(variantRepository.findByPerfumeIdAndIsActiveTrueOrderByPriceJodAsc("p-1")).thenReturn(List.of());
        when(repository.save(any(ReviewEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        CreateReviewRequest req = new CreateReviewRequest(
                null, "Salma", null, "Amman", null, 5, "Long lasting!", null, null, false, "APPROVED");
        ResponseEntity<ReviewDto> res = controller().createForPerfume("p-1", req);

        assertEquals(HttpStatus.CREATED, res.getStatusCode());
        assertEquals("PENDING_MODERATION", res.getBody().status());
        assertTrue(res.getBody().verifiedBuyer());
        assertTrue(res.getBody().verified());
    }

    @Test
    void duplicateReviewBySameUserAndPerfumeIsRejected() {
        RequesterContextHolder.setContext(new RequesterContext("buyer-1", Set.of("ROLE_CUSTOMER"), Locale.ENGLISH));
        when(perfumeRepository.existsById(new PerfumeId("p-1"))).thenReturn(true);
        when(repository.existsByUserIdAndPerfumeId("buyer-1", "p-1")).thenReturn(true);

        CreateReviewRequest req = new CreateReviewRequest(
                "p-1", "Tariq", null, "Amman", null, 5, "Again", null, null, false, null);

        DomainException ex = assertThrows(DomainException.class, () -> controller().createForPerfume("p-1", req));
        assertEquals("DUPLICATE_REVIEW", ex.getCode());
    }

    @Test
    void adminModerateApproveUpdatesPerfumeAggregateRatingAndCount() {
        ReviewEntity pending = new ReviewEntity(
                "r-2", "p-1", "buyer-2", "Omar", null, "Irbid", null, 4,
                "Good longevity", null, null, true, "PENDING_MODERATION");
        ReviewEntity otherApproved = new ReviewEntity(
                "r-3", "p-1", "buyer-3", "Noor", null, "Amman", null, 5,
                "Masterpiece", null, null, true, "APPROVED");
        PerfumeEntity perfume = new PerfumeEntity(
                new PerfumeId("p-1"), "Oud Royal", new BigDecimal("85.00"),
                new ScentProfile("Oud", "Rose", "Amber"), new BottleVolume(100),
                Concentration.EAU_DE_PARFUM, 20);

        when(repository.findById("r-2")).thenReturn(Optional.of(pending));
        when(repository.save(any(ReviewEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(perfumeRepository.findById(new PerfumeId("p-1"))).thenReturn(Optional.of(perfume));
        when(repository.findByPerfumeIdAndStatusIgnoreCase("p-1", "APPROVED"))
                .thenReturn(List.of(pending, otherApproved));

        ResponseEntity<ReviewDto> moderated = controller().moderate(
                "r-2", new ModerateReviewRequest("APPROVE", null, null, null, null, null));

        assertEquals(HttpStatus.OK, moderated.getStatusCode());
        assertEquals("APPROVED", moderated.getBody().status());
        assertEquals(new BigDecimal("4.50"), perfume.getRating());
        assertEquals(2, perfume.getReviewCount());
        verify(perfumeRepository).save(perfume);

        assertEquals(HttpStatus.NO_CONTENT, controller().delete("r-2").getStatusCode());
        verify(repository).deleteById("r-2");
    }

    @Test
    void getByIdThrowsWhenReviewMissing() {
        when(repository.findById("missing")).thenReturn(Optional.empty());

        DomainException ex = assertThrows(DomainException.class, () -> controller().getById("missing"));
        assertEquals("REVIEW_NOT_FOUND", ex.getCode());
    }

    @Test
    void getByIdHidesPendingAndRejectedReviewsFromNonAdmins() {
        ReviewEntity pending = new ReviewEntity(
                "r-pend", "p-1", "buyer-1", "Omar", null, "Amman", null, 4,
                "Pending text", null, null, false, "PENDING_MODERATION");
        ReviewEntity rejected = new ReviewEntity(
                "r-rej", "p-1", "buyer-2", "Lina", null, "Amman", null, 1,
                "Rejected text", null, null, false, "REJECTED");
        ReviewEntity approved = new ReviewEntity(
                "r-app", "p-1", "buyer-3", "Noor", null, "Amman", null, 5,
                "Approved text", null, null, true, "APPROVED");

        when(repository.findById("r-pend")).thenReturn(Optional.of(pending));
        when(repository.findById("r-rej")).thenReturn(Optional.of(rejected));
        when(repository.findById("r-app")).thenReturn(Optional.of(approved));

        assertEquals("REVIEW_NOT_FOUND",
                assertThrows(DomainException.class, () -> controller().getById("r-pend")).getCode());
        assertEquals("REVIEW_NOT_FOUND",
                assertThrows(DomainException.class, () -> controller().getById("r-rej")).getCode());
        assertEquals(HttpStatus.OK, controller().getById("r-app").getStatusCode());

        RequesterContextHolder.setContext(new RequesterContext("admin-1", Set.of("ROLE_ADMIN"), Locale.ENGLISH));
        assertEquals(HttpStatus.OK, controller().getById("r-pend").getStatusCode());
        assertEquals(HttpStatus.OK, controller().getById("r-rej").getStatusCode());
    }

    @Test
    void adminModerateRejectsInvalidStatusString() {
        ReviewEntity pending = new ReviewEntity(
                "r-2", "p-1", "buyer-2", "Omar", null, "Irbid", null, 4,
                "Good longevity", null, null, true, "PENDING_MODERATION");
        when(repository.findById("r-2")).thenReturn(Optional.of(pending));

        DomainException ex = assertThrows(DomainException.class, () -> controller().moderate(
                "r-2", new ModerateReviewRequest(null, "BOGUS_STATUS", null, null, null, null)));
        assertEquals("INVALID_MODERATION_ACTION", ex.getCode());
    }

    @Test
    void adminDuplicateReviewThrowsConflictAndBlankAuthorNameFallsBackToProfile() {
        RequesterContextHolder.setContext(new RequesterContext("admin-1", Set.of("ROLE_ADMIN"), Locale.ENGLISH));
        when(repository.existsByUserIdAndPerfumeId("admin-1", "p-1")).thenReturn(true);

        CreateReviewRequest dupReq = new CreateReviewRequest(
                "p-1", null, null, "Amman", null, 5, "Dup", null, null, true, "APPROVED");
        assertEquals("DUPLICATE_REVIEW",
                assertThrows(DomainException.class, () -> controller().create(dupReq)).getCode());

        RequesterContextHolder.setContext(new RequesterContext("buyer-7", Set.of("ROLE_CUSTOMER"), Locale.ENGLISH));
        when(repository.existsByUserIdAndPerfumeId("buyer-7", "p-2")).thenReturn(false);
        when(orderRepository.findByCustomerIdOrderByCreatedAtDesc("buyer-7")).thenReturn(List.of());
        when(authRepository.findById(new AuthId("buyer-7")))
                .thenReturn(Optional.of(new AuthEntity(new AuthId("buyer-7"), "b7@ruml.jo", "hash", "CUSTOMER", "Layla Hassan", null)));
        when(repository.save(any(ReviewEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        CreateReviewRequest blankAuthor = new CreateReviewRequest(
                "p-2", "  ", null, "Amman", null, 5, "Lovely", null, null, false, null);
        ResponseEntity<ReviewDto> created = controller().create(blankAuthor);
        assertEquals("Layla Hassan", created.getBody().authorName());
    }
}
