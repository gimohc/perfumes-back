package com.ruml.ecommerce.presentation.controller.audit;

import com.ruml.ecommerce.core.audit.entity.readmodel.AuditReadModel;
import com.ruml.ecommerce.core.audit.factory.request.ListAuditLogsRequest;
import com.ruml.ecommerce.core.audit.factory.response.ListAuditLogsResponse;
import com.ruml.ecommerce.core.audit.usecase.ListAuditLogsQuery;
import com.ruml.ecommerce.core.shared.entity.pagination.PageResult;
import java.lang.reflect.Method;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuditControllerTest {

    @Mock
    private ListAuditLogsQuery listAuditLogsQuery;

    @Test
    void getAuditLogsRequiresAdminRoleAndPassesPagination() throws Exception {
        Method method = AuditController.class.getMethod("getAuditLogs", int.class, int.class, String.class, String.class);
        PreAuthorize preAuthorize = method.getAnnotation(PreAuthorize.class);
        assertNotNull(preAuthorize);
        assertEquals("hasAnyRole('ADMIN', 'SUPER_ADMIN')", preAuthorize.value());

        AuditReadModel model = new AuditReadModel("a-1", "admin-1", "ROLE_UPDATE", "user:2", Instant.now());
        when(listAuditLogsQuery.execute(any()))
                .thenReturn(new ListAuditLogsResponse(new PageResult<>(List.of(model), 1, 5, 6, 2, false, true)));

        AuditController controller = new AuditController(listAuditLogsQuery);
        ResponseEntity<ListAuditLogsResponse> response = controller.getAuditLogs(1, 5, "timestamp", "ASC");

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(1, response.getBody().page().content().size());

        ArgumentCaptor<ListAuditLogsRequest> captor = ArgumentCaptor.forClass(ListAuditLogsRequest.class);
        verify(listAuditLogsQuery).execute(captor.capture());
        assertEquals(1, captor.getValue().query().page());
        assertEquals(5, captor.getValue().query().size());
        assertEquals("ASC", captor.getValue().query().sortDirection());
    }
}
