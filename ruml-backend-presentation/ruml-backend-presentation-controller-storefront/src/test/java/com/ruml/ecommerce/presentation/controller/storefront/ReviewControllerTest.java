package com.ruml.ecommerce.presentation.controller.storefront;

import com.ruml.ecommerce.core.shared.entity.pagination.PageResult;
import com.ruml.ecommerce.core.shared.exception.DomainException;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContext;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContextHolder;
import com.ruml.ecommerce.core.storefront.dao.ReviewRepository;
import com.ruml.ecommerce.core.storefront.entity.ReviewEntity;
import com.ruml.ecommerce.presentation.controller.storefront.ReviewController.CreateReviewRequest;
import com.ruml.ecommerce.presentation.controller.storefront.ReviewController.ModerateReviewRequest;
import com.ruml.ecommerce.presentation.controller.storefront.ReviewController.ReviewDto;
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

        ReviewController controller = new ReviewController(repository);
        ResponseEntity<PageResult<ReviewDto>> res = controller.list(0, 20, "createdAt", "DESC", "p-1", "PENDING", true);

        assertEquals(HttpStatus.OK, res.getStatusCode());
        assertEquals(1, res.getBody().content().size());
        verify(repository).search(eq("p-1"), eq("APPROVED"), any(Pageable.class));
    }

    @Test
    void adminListCanInspectAllStatuses() {
        RequesterContextHolder.setContext(new RequesterContext("admin-1", Set.of("ROLE_ADMIN"), Locale.ENGLISH));
        when(repository.search(isNull(), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        ReviewController controller = new ReviewController(repository);
        controller.list(0, 20, "createdAt", "DESC", null, null, true);

        verify(repository).search(isNull(), isNull(), any(Pageable.class));
    }

    @Test
    void customerCreatedReviewStartsPendingAndUnverified() {
        RequesterContextHolder.setContext(new RequesterContext("buyer-1", Set.of("ROLE_CUSTOMER"), Locale.ENGLISH));
        when(repository.save(any(ReviewEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        ReviewController controller = new ReviewController(repository);
        CreateReviewRequest req = new CreateReviewRequest(
                "p-1", "Tariq", null, "Amman", null, 5, "Great!", null, null, true, "APPROVED");
        ResponseEntity<ReviewDto> res = controller.create(req);

        assertEquals(HttpStatus.CREATED, res.getStatusCode());
        assertEquals("PENDING", res.getBody().status());
        assertFalse(res.getBody().verified());
    }

    @Test
    void adminModerateAndDeleteReviewWork() {
        ReviewEntity review = new ReviewEntity(
                "r-2", "p-1", "Omar", null, "Irbid", null, 4,
                "Good longevity", null, null, false, "PENDING");
        when(repository.findById("r-2")).thenReturn(Optional.of(review));
        when(repository.save(any(ReviewEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        ReviewController controller = new ReviewController(repository);
        ResponseEntity<ReviewDto> moderated = controller.patch(
                "r-2", new ModerateReviewRequest("approved", true, 5, "Excellent longevity", null));

        assertEquals(HttpStatus.OK, moderated.getStatusCode());
        assertEquals("APPROVED", moderated.getBody().status());
        assertTrue(moderated.getBody().verified());
        assertEquals(5, moderated.getBody().rating());

        when(repository.existsById("r-2")).thenReturn(true);
        assertEquals(HttpStatus.NO_CONTENT, controller.delete("r-2").getStatusCode());
        verify(repository).deleteById("r-2");
    }

    @Test
    void getByIdThrowsWhenReviewMissing() {
        when(repository.findById("missing")).thenReturn(Optional.empty());
        ReviewController controller = new ReviewController(repository);

        DomainException ex = assertThrows(DomainException.class, () -> controller.getById("missing"));
        assertEquals("REVIEW_NOT_FOUND", ex.getCode());
    }
}
