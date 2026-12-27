package com.ruml.ecommerce.core.audit.usecase.impl;

import com.ruml.ecommerce.core.audit.entity.readmodel.AuditReadModel;
import com.ruml.ecommerce.core.audit.factory.request.ListAuditLogsRequest;
import com.ruml.ecommerce.core.audit.factory.response.ListAuditLogsResponse;
import com.ruml.ecommerce.core.audit.port.AuditReadPort;
import com.ruml.ecommerce.core.shared.entity.pagination.PageQuery;
import com.ruml.ecommerce.core.shared.entity.pagination.PageResult;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DefaultListAuditLogsQueryTest {

    @Mock
    private AuditReadPort auditReadPort;

    @Test
    void delegatesPageQueryToAuditReadPort() {
        PageQuery query = new PageQuery(0, 10, "timestamp", "DESC");
        AuditReadModel entry = new AuditReadModel("a-1", "admin-1", "ORDER_CANCELLED", "order:1", Instant.now());
        PageResult<AuditReadModel> page = new PageResult<>(List.of(entry), 0, 10, 1, 1, true, true);
        when(auditReadPort.findAuditLogs(query)).thenReturn(page);

        DefaultListAuditLogsQuery useCase = new DefaultListAuditLogsQuery(auditReadPort);
        ListAuditLogsResponse response = useCase.execute(new ListAuditLogsRequest(query));

        verify(auditReadPort).findAuditLogs(query);
        assertEquals(1, response.page().content().size());
        assertEquals("ORDER_CANCELLED", response.page().content().get(0).action());
    }
}
