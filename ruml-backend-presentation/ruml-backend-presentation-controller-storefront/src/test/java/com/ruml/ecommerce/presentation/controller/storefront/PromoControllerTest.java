package com.ruml.ecommerce.presentation.controller.storefront;

import com.ruml.ecommerce.core.order.port.PromoCodePort.DiscountType;
import com.ruml.ecommerce.core.order.usecase.PromoService;
import com.ruml.ecommerce.core.order.usecase.PromoService.PromoCalculation;
import com.ruml.ecommerce.core.shared.exception.DomainException;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContext;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContextHolder;
import com.ruml.ecommerce.core.storefront.dao.PromoCodeRepository;
import com.ruml.ecommerce.core.storefront.entity.PromoCodeEntity;
import com.ruml.ecommerce.presentation.controller.shared.AuditedAdminAction;
import com.ruml.ecommerce.presentation.controller.storefront.PromoController.PromoDto;
import com.ruml.ecommerce.presentation.controller.storefront.PromoController.PromoRequest;
import com.ruml.ecommerce.presentation.controller.storefront.PromoController.ValidatePromoRequest;
import com.ruml.ecommerce.presentation.controller.storefront.PromoController.ValidatePromoResponse;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.time.Instant;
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
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PromoControllerTest {

    @Mock
    private PromoCodeRepository promoCodeRepository;

    @Mock
    private PromoService promoService;

    @AfterEach
    void tearDown() {
        RequesterContextHolder.clearContext();
    }

    @Test
    void validateDelegatesToPromoServiceWithAuthenticatedUser() {
        RequesterContextHolder.setContext(new RequesterContext("u-1", Set.of("ROLE_CUSTOMER"), Locale.ENGLISH));
        when(promoService.validateAndCalculate("WELCOME10", new BigDecimal("100.00"), "u-1", "a@b.com"))
                .thenReturn(new PromoCalculation(
                        "p-1", "WELCOME10", DiscountType.PERCENTAGE,
                        new BigDecimal("10.00"), new BigDecimal("10.00"), new BigDecimal("90.00"), false));

        PromoController controller = new PromoController(promoCodeRepository, promoService);
        ResponseEntity<ValidatePromoResponse> res = controller.validate(
                new ValidatePromoRequest("WELCOME10", new BigDecimal("100.00"), "a@b.com"));

        assertEquals(HttpStatus.OK, res.getStatusCode());
        assertTrue(res.getBody().valid());
        assertEquals(new BigDecimal("10.00"), res.getBody().discountAmount());
        assertEquals(new BigDecimal("90.00"), res.getBody().discountedSubtotal());
    }

    @Test
    void adminCrudCreatesListsUpdatesAndDeletesPromo() {
        PromoController controller = new PromoController(promoCodeRepository, promoService);
        PromoRequest req = new PromoRequest(
                "vip15", "PERCENTAGE", new BigDecimal("15.00"), new BigDecimal("50.00"),
                100, 1, null, Instant.now().plusSeconds(86400), true, false, "VIP discount");

        when(promoCodeRepository.existsByCodeIgnoreCase("VIP15")).thenReturn(false);
        when(promoCodeRepository.save(any(PromoCodeEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        ResponseEntity<PromoDto> created = controller.create(req);
        assertEquals(HttpStatus.CREATED, created.getStatusCode());
        assertEquals("VIP15", created.getBody().code());
        assertEquals("PERCENTAGE", created.getBody().discountType());

        PromoCodeEntity existing = new PromoCodeEntity(
                "promo-id", "VIP15", "PERCENTAGE", new BigDecimal("15.00"), new BigDecimal("50.00"),
                100, 1, null, null, true, false, "VIP", null);
        when(promoCodeRepository.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(List.of(existing)));
        assertEquals(1, controller.list(0, 20, "createdAt", "DESC").getBody().content().size());

        when(promoCodeRepository.findById("promo-id")).thenReturn(Optional.of(existing));
        when(promoCodeRepository.existsByCodeIgnoreCaseAndIdNot("VIP20", "promo-id")).thenReturn(false);
        PromoRequest updateReq = new PromoRequest(
                "vip20", "PERCENTAGE", new BigDecimal("20.00"), new BigDecimal("60.00"),
                50, 1, null, null, false, false, "Updated");
        ResponseEntity<PromoDto> updated = controller.update("promo-id", updateReq);
        assertEquals("VIP20", updated.getBody().code());
        assertEquals(new BigDecimal("20.00"), updated.getBody().value());

        when(promoCodeRepository.existsById("promo-id")).thenReturn(true);
        assertEquals(HttpStatus.NO_CONTENT, controller.delete("promo-id").getStatusCode());
        verify(promoCodeRepository).deleteById("promo-id");
    }

    @Test
    void adminCreateRejectsDuplicateAndInvalidPercentage() {
        PromoController controller = new PromoController(promoCodeRepository, promoService);
        PromoRequest badPct = new PromoRequest(
                "OVER", "PERCENTAGE", new BigDecimal("150.00"), BigDecimal.ZERO,
                null, null, null, null, true, false, null);
        assertEquals("INVALID_DISCOUNT_VALUE",
                assertThrows(DomainException.class, () -> controller.create(badPct)).getCode());

        PromoRequest dup = new PromoRequest(
                "DUP", "FIXED", new BigDecimal("10.00"), BigDecimal.ZERO,
                null, null, null, null, true, false, null);
        when(promoCodeRepository.existsByCodeIgnoreCase("DUP")).thenReturn(true);
        assertEquals("CONFLICT",
                assertThrows(DomainException.class, () -> controller.create(dup)).getCode());

        when(promoCodeRepository.findById("missing")).thenReturn(Optional.empty());
        assertEquals("PROMO_NOT_FOUND",
                assertThrows(DomainException.class, () -> controller.getById("missing")).getCode());
    }

    @Test
    void adminPromoWriteEndpointsAreAudited() throws Exception {
        Method create = PromoController.class.getMethod("create", PromoRequest.class);
        Method update = PromoController.class.getMethod("update", String.class, PromoRequest.class);
        Method delete = PromoController.class.getMethod("delete", String.class);

        AuditedAdminAction createAudit = create.getAnnotation(AuditedAdminAction.class);
        AuditedAdminAction updateAudit = update.getAnnotation(AuditedAdminAction.class);
        AuditedAdminAction deleteAudit = delete.getAnnotation(AuditedAdminAction.class);

        assertEquals("PROMO_CREATE", createAudit.action());
        assertEquals("promo_code", createAudit.resource());
        assertEquals("PROMO_UPDATE", updateAudit.action());
        assertEquals("promo_code", updateAudit.resource());
        assertEquals("PROMO_DELETE", deleteAudit.action());
        assertEquals("promo_code", deleteAudit.resource());
    }
}
