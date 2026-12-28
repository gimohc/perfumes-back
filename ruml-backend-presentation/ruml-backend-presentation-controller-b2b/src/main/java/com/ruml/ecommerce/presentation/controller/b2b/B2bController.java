package com.ruml.ecommerce.presentation.controller.b2b;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.Instant;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import com.ruml.ecommerce.core.b2b.factory.request.NegotiateQuoteRequest;
import com.ruml.ecommerce.core.b2b.factory.request.SubmitQuoteRequest;
import com.ruml.ecommerce.core.b2b.factory.request.ListInvoicesRequest;
import com.ruml.ecommerce.core.b2b.factory.response.NegotiateQuoteResponse;
import com.ruml.ecommerce.core.b2b.factory.response.SubmitQuoteResponse;
import com.ruml.ecommerce.core.b2b.factory.response.ListInvoicesResponse;
import com.ruml.ecommerce.core.b2b.usecase.ApproveQuoteUseCase;
import com.ruml.ecommerce.core.b2b.usecase.ConvertQuoteToOrderUseCase;
import com.ruml.ecommerce.core.b2b.usecase.ConvertQuoteToOrderUseCase.ConvertQuoteToOrderResult;
import com.ruml.ecommerce.core.b2b.usecase.NegotiateQuoteUseCase;
import com.ruml.ecommerce.core.b2b.usecase.RejectQuoteUseCase;
import com.ruml.ecommerce.core.b2b.usecase.SubmitQuoteUseCase;
import com.ruml.ecommerce.core.b2b.usecase.ListInvoicesQuery;
import com.ruml.ecommerce.core.shared.entity.pagination.PageQuery;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContext;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContextHolder;
import com.ruml.ecommerce.presentation.controller.shared.AuditedAdminAction;

@RestController
@Tag(name = "B2B", description = "B2B Quotes & Invoices API")
@RequestMapping("/api/b2b")
public class B2bController {

    private final SubmitQuoteUseCase submitQuoteUseCase;
    private final ListInvoicesQuery listInvoicesQuery;
    private final NegotiateQuoteUseCase negotiateQuoteUseCase;
    private final ApproveQuoteUseCase approveQuoteUseCase;
    private final RejectQuoteUseCase rejectQuoteUseCase;
    private final ConvertQuoteToOrderUseCase convertQuoteToOrderUseCase;

    public B2bController(
            SubmitQuoteUseCase submitQuoteUseCase,
            ListInvoicesQuery listInvoicesQuery,
            NegotiateQuoteUseCase negotiateQuoteUseCase,
            ApproveQuoteUseCase approveQuoteUseCase,
            RejectQuoteUseCase rejectQuoteUseCase,
            ConvertQuoteToOrderUseCase convertQuoteToOrderUseCase) {
        this.submitQuoteUseCase = submitQuoteUseCase;
        this.listInvoicesQuery = listInvoicesQuery;
        this.negotiateQuoteUseCase = negotiateQuoteUseCase;
        this.approveQuoteUseCase = approveQuoteUseCase;
        this.rejectQuoteUseCase = rejectQuoteUseCase;
        this.convertQuoteToOrderUseCase = convertQuoteToOrderUseCase;
    }

    @PostMapping("/quotes")
    @Operation(summary = "Submit a new B2B bespoke quote")
    public ResponseEntity<SubmitQuoteResponse> submitQuote(@Valid @RequestBody SubmitQuoteRequest request) {
        SubmitQuoteResponse response = submitQuoteUseCase.execute(request);
        return ResponseEntity.ok(response);
    }

    @PatchMapping("/quotes/{id}/negotiate")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @AuditedAdminAction(action = "B2B_QUOTE_NEGOTIATE", resource = "b2b_quote")
    @Operation(summary = "Negotiate terms for a B2B quote (Admin only)")
    public ResponseEntity<NegotiateQuoteResponse> negotiateQuote(
            @PathVariable String id,
            @Valid @RequestBody NegotiateQuoteBody body) {
        NegotiateQuoteResponse response = negotiateQuoteUseCase.execute(
                new NegotiateQuoteRequest(id, body.customPrice(), body.minOrderQuantity(), body.expirationDate()));
        return ResponseEntity.ok(response);
    }

    @PostMapping("/quotes/{id}/approve")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @AuditedAdminAction(action = "B2B_QUOTE_APPROVE", resource = "b2b_quote")
    @Operation(summary = "Approve a negotiated B2B quote (Admin only)")
    public ResponseEntity<NegotiateQuoteResponse> approveQuote(@PathVariable String id) {
        return ResponseEntity.ok(approveQuoteUseCase.execute(id));
    }

    @PostMapping("/quotes/{id}/reject")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @AuditedAdminAction(action = "B2B_QUOTE_REJECT", resource = "b2b_quote")
    @Operation(summary = "Reject a B2B quote (Admin only)")
    public ResponseEntity<NegotiateQuoteResponse> rejectQuote(@PathVariable String id) {
        return ResponseEntity.ok(rejectQuoteUseCase.execute(id));
    }

    @PostMapping("/quotes/{id}/convert-to-order")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @AuditedAdminAction(action = "B2B_QUOTE_CONVERT", resource = "b2b_quote")
    @Operation(summary = "Convert an approved B2B quote into an order (Admin only)")
    public ResponseEntity<ConvertQuoteToOrderResult> convertQuoteToOrder(@PathVariable String id) {
        RequesterContext requester = RequesterContextHolder.getContext();
        String customerId = (requester != null && requester.userId() != null && !requester.userId().isBlank())
                ? requester.userId()
                : null;
        return ResponseEntity.ok(convertQuoteToOrderUseCase.execute(id, customerId));
    }

    @GetMapping("/invoices")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @Operation(summary = "List all generated invoices")
    public ResponseEntity<ListInvoicesResponse> listInvoices(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDirection) {
        
        PageQuery query = new PageQuery(page, size, sortBy, sortDirection);
        ListInvoicesResponse response = listInvoicesQuery.execute(new ListInvoicesRequest(query));
        return ResponseEntity.ok(response);
    }

    public record NegotiateQuoteBody(
            @NotNull(message = "Custom price is required")
            @DecimalMin(value = "0.01", message = "Custom price must be greater than zero")
            BigDecimal customPrice,

            @Min(value = 1, message = "Minimum order quantity must be at least 1")
            @Max(value = 100000, message = "Minimum order quantity must not exceed 100000")
            int minOrderQuantity,

            @NotNull(message = "Expiration date is required")
            @Future(message = "Expiration date must be in the future")
            Instant expirationDate
    ) {}
}
