package com.ruml.ecommerce.presentation.controller.order;

import com.ruml.ecommerce.core.order.factory.request.CheckoutQuoteRequest;
import com.ruml.ecommerce.core.order.factory.response.CheckoutQuoteResponse;
import com.ruml.ecommerce.core.order.usecase.PricingCalculationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Checkout", description = "Server-authoritative checkout pricing & shipping quote API")
@RequestMapping("/api/checkout")
public class CheckoutQuoteController {

    private final PricingCalculationService pricingCalculationService;

    public CheckoutQuoteController(PricingCalculationService pricingCalculationService) {
        this.pricingCalculationService = pricingCalculationService;
    }

    @PostMapping("/quote")
    @Operation(summary = "Calculate server-authoritative checkout quote with VAT, volume tiers, and regional shipping")
    public ResponseEntity<CheckoutQuoteResponse> calculateQuote(@Valid @RequestBody CheckoutQuoteRequest request) {
        if (request == null || request.items() == null || request.items().isEmpty()) {
            return ResponseEntity.badRequest().build();
        }
        CheckoutQuoteResponse quote = pricingCalculationService.calculateQuote(
                request.items(),
                request.country(),
                request.governorate(),
                request.promoCode(),
                request.displayCurrency());
        return ResponseEntity.ok(quote);
    }
}
