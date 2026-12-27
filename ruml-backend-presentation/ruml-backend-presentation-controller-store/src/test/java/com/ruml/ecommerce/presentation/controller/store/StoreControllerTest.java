package com.ruml.ecommerce.presentation.controller.store;

import com.ruml.ecommerce.core.store.factory.request.UpdateStoreSettingsRequest;
import com.ruml.ecommerce.core.store.factory.response.UpdateStoreSettingsResponse;
import com.ruml.ecommerce.core.store.usecase.GetStoreSettingsUseCase;
import com.ruml.ecommerce.core.store.usecase.UpdateStoreSettingsUseCase;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.prepost.PreAuthorize;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StoreControllerTest {

    @Mock
    private GetStoreSettingsUseCase getStoreSettingsUseCase;

    @Mock
    private UpdateStoreSettingsUseCase updateStoreSettingsUseCase;

    @Test
    void updateStoreSettingsRequiresAdminAndIgnoresClientStoreId() throws Exception {
        Method method = StoreController.class.getMethod("updateStoreSettings", UpdateStoreSettingsRequest.class);
        PreAuthorize preAuthorize = method.getAnnotation(PreAuthorize.class);
        assertNotNull(preAuthorize);
        assertEquals("hasAnyRole('ADMIN', 'SUPER_ADMIN')", preAuthorize.value());

        when(updateStoreSettingsUseCase.execute(any())).thenReturn(new UpdateStoreSettingsResponse(null));

        StoreController controller = new StoreController(getStoreSettingsUseCase, updateStoreSettingsUseCase);
        UpdateStoreSettingsRequest tampered = new UpdateStoreSettingsRequest(
                "arbitrary-evil-store-id",
                "JOD",
                1,
                new BigDecimal("150.00"),
                "ops@ruml.jo",
                "+962790000000");

        controller.updateStoreSettings(tampered);

        ArgumentCaptor<UpdateStoreSettingsRequest> captor = ArgumentCaptor.forClass(UpdateStoreSettingsRequest.class);
        verify(updateStoreSettingsUseCase).execute(captor.capture());
        assertEquals(StoreController.DEFAULT_STORE_ID, captor.getValue().storeId());
        assertEquals("JOD", captor.getValue().currency());
    }
}
