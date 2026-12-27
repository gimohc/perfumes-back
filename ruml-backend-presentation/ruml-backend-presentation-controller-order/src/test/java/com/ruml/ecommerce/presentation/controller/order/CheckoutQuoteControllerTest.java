package com.ruml.ecommerce.presentation.controller.order;

import com.ruml.ecommerce.core.order.factory.request.CheckoutQuoteRequest;
import com.ruml.ecommerce.core.order.factory.request.SubmitOrderRequest.CartItemRequest;
import com.ruml.ecommerce.core.order.factory.response.CheckoutQuoteResponse;
import com.ruml.ecommerce.core.order.usecase.PricingCalculationService;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CheckoutQuoteControllerTest {

    @Mock
    private PricingCalculationService pricingCalculationService;

    @Test
    void rejectsEmptyQuoteRequestAndDelegatesValidRequest() {
        CheckoutQuoteController controller = new CheckoutQuoteController(pricingCalculationService);

        ResponseEntity<CheckoutQuoteResponse> bad = controller.calculateQuote(
                new CheckoutQuoteRequest(List.of(), "Jordan", "Amman", null, "JOD"));
        assertEquals(HttpStatus.BAD_REQUEST, bad.getStatusCode());
        verifyNoInteractions(pricingCalculationService);

        List<CartItemRequest> items = List.of(new CartItemRequest("p-1", 2));
        CheckoutQuoteResponse expected = new CheckoutQuoteResponse(
                List.of(),
                new BigDecimal("100.00"),
                new BigDecimal("0.00"),
                new BigDecimal("12.00"),
                new BigDecimal("200.00"),
                new BigDecimal("100.00"),
                new BigDecimal("0.1600"),
                false,
                new BigDecimal("16.00"),
                new BigDecimal("128.00"),
                "JOD",
                "USD",
                new BigDecimal("1.4100"),
                "AE",
                new BigDecimal("141.00"),
                new BigDecimal("0.00"),
                new BigDecimal("16.92"),
                new BigDecimal("282.00"),
                new BigDecimal("141.00"),
                new BigDecimal("22.56"),
                new BigDecimal("180.48"),
                null);
        when(pricingCalculationService.calculateQuote(items, "UAE", null, null, "USD"))
                .thenReturn(expected);

        ResponseEntity<CheckoutQuoteResponse> ok = controller.calculateQuote(
                new CheckoutQuoteRequest(items, "UAE", null, null, "USD"));
        assertEquals(HttpStatus.OK, ok.getStatusCode());
        assertEquals(expected, ok.getBody());
        verify(pricingCalculationService).calculateQuote(items, "UAE", null, null, "USD");
    }
}
