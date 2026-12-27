package com.ruml.ecommerce.core.order.usecase;

import com.ruml.ecommerce.core.order.factory.request.GetOrderByIdRequest;
import com.ruml.ecommerce.core.order.factory.response.OrderResponse;
import com.ruml.ecommerce.core.shared.usecase.FunctionalUseCase;

public interface GetOrderByIdQuery extends FunctionalUseCase<GetOrderByIdRequest, OrderResponse> {
}
