package com.ruml.ecommerce.core.perfume.factory.response;

import com.ruml.ecommerce.core.perfume.entity.readmodel.PerfumeReadModel;
import java.util.List;

public record GetPerfumesResponse(List<PerfumeReadModel> perfumes) {}
