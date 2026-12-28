package com.ruml.ecommerce.core.audit.usecase;

import com.ruml.ecommerce.core.audit.entity.readmodel.AuditReadModel;
import com.ruml.ecommerce.core.audit.factory.request.LogAuditActionRequest;
import com.ruml.ecommerce.core.shared.usecase.FunctionalUseCase;

public interface LogAuditActionUseCase extends FunctionalUseCase<LogAuditActionRequest, AuditReadModel> {
}
