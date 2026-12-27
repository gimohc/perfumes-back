package com.ruml.ecommerce.presentation.controller.store;

import org.springframework.web.bind.annotation.RestController;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.web.bind.annotation.RequestMapping;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;

import com.ruml.ecommerce.core.store.factory.request.GetStoreSettingsRequest;
import com.ruml.ecommerce.core.store.factory.request.UpdateStoreSettingsRequest;
import com.ruml.ecommerce.core.store.factory.response.GetStoreSettingsResponse;
import com.ruml.ecommerce.core.store.factory.response.UpdateStoreSettingsResponse;
import com.ruml.ecommerce.core.store.usecase.GetStoreSettingsUseCase;
import com.ruml.ecommerce.core.store.usecase.UpdateStoreSettingsUseCase;
import com.ruml.ecommerce.presentation.controller.shared.AuditedAdminAction;

@RestController
@Tag(name = "Store", description = "Store Settings API")
@RequestMapping("/api/settings/store")
public class StoreController {

    public static final String DEFAULT_STORE_ID = "store-uuid-0001";

    private final GetStoreSettingsUseCase getStoreSettingsUseCase;
    private final UpdateStoreSettingsUseCase updateStoreSettingsUseCase;

    public StoreController(GetStoreSettingsUseCase getStoreSettingsUseCase, UpdateStoreSettingsUseCase updateStoreSettingsUseCase) {
        this.getStoreSettingsUseCase = getStoreSettingsUseCase;
        this.updateStoreSettingsUseCase = updateStoreSettingsUseCase;
    }

    @GetMapping
    @Operation(summary = "Get store settings")
    public ResponseEntity<GetStoreSettingsResponse> getStoreSettings() {
        GetStoreSettingsResponse response = getStoreSettingsUseCase.execute(new GetStoreSettingsRequest(DEFAULT_STORE_ID));
        return ResponseEntity.ok(response);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @AuditedAdminAction(action = "STORE_SETTINGS_UPDATE", resource = "store_settings")
    @Operation(summary = "Update store settings")
    public ResponseEntity<UpdateStoreSettingsResponse> updateStoreSettings(@Valid @RequestBody UpdateStoreSettingsRequest request) {
        UpdateStoreSettingsRequest sanitizedRequest = new UpdateStoreSettingsRequest(
                DEFAULT_STORE_ID,
                request.currency(),
                request.minimumOrderQuantity(),
                request.freeShippingThreshold(),
                request.contactEmail(),
                request.contactPhone(),
                request.addressEn(),
                request.addressAr(),
                request.deliveryFees(),
                request.workingHours(),
                request.holidays(),
                request.cliqAlias(),
                request.cliqBankEn(),
                request.cliqBankAr(),
                request.carFreshenerMoq(),
                request.b2bMoq(),
                request.freshenerPrices(),
                request.taxRate(),
                request.taxInclusive(),
                request.usdExchangeRate()
        );
        UpdateStoreSettingsResponse response = updateStoreSettingsUseCase.execute(sanitizedRequest);
        return ResponseEntity.ok(response);
    }
}
