package com.ruml.ecommerce.core.perfume.dao.jpa;

import com.ruml.ecommerce.core.perfume.entity.PerfumeEntity;
import com.ruml.ecommerce.core.perfume.entity.ProductVariantEntity;
import com.ruml.ecommerce.core.perfume.entity.readmodel.PerfumeReadModel;
import com.ruml.ecommerce.core.perfume.entity.readmodel.ProductVariantReadModel;
import com.ruml.ecommerce.core.perfume.identity.PerfumeId;
import com.ruml.ecommerce.core.perfume.port.PerfumeReadPort;
import com.ruml.ecommerce.core.shared.dao.pagination.PaginationMapper;
import com.ruml.ecommerce.core.shared.entity.pagination.PageQuery;
import com.ruml.ecommerce.core.shared.entity.pagination.PageResult;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

@Repository
public class JpaPerfumeReadPortAdapter implements PerfumeReadPort {

    private final PerfumeRepository repository;
    private final ProductVariantRepository variantRepository;

    public JpaPerfumeReadPortAdapter(PerfumeRepository repository, ProductVariantRepository variantRepository) {
        this.repository = repository;
        this.variantRepository = variantRepository;
    }

    @Override
    public PageResult<PerfumeReadModel> findPerfumes(PageQuery query) {
        Pageable pageable = PaginationMapper.toPageable(query, PaginationMapper.PERFUME_SORT_FIELDS);
        Page<PerfumeEntity> page = repository.findAll(pageable);
        Map<String, List<ProductVariantEntity>> variantsByPerfume = loadActiveVariants(page.getContent());
        return PaginationMapper.toPageResult(
                page,
                entity -> toReadModel(entity, variantsByPerfume.getOrDefault(entity.getId().value(), List.of())));
    }

    @Override
    public Optional<PerfumeReadModel> findById(PerfumeId id) {
        return repository.findById(id).map(entity -> {
            List<ProductVariantEntity> variants =
                    variantRepository.findByPerfumeIdAndIsActiveTrueOrderByPriceJodAsc(entity.getId().value());
            return toReadModel(entity, variants);
        });
    }

    private Map<String, List<ProductVariantEntity>> loadActiveVariants(List<PerfumeEntity> perfumes) {
        if (perfumes.isEmpty()) {
            return Map.of();
        }
        List<String> ids = perfumes.stream().map(p -> p.getId().value()).toList();
        return variantRepository.findByPerfumeIdInAndIsActiveTrueOrderByPriceJodAsc(ids).stream()
                .collect(Collectors.groupingBy(ProductVariantEntity::getPerfumeId));
    }

    public static PerfumeReadModel toReadModel(PerfumeEntity entity) {
        return toReadModel(entity, List.of());
    }

    public static PerfumeReadModel toReadModel(PerfumeEntity entity, List<ProductVariantEntity> variants) {
        var profile = entity.getScentProfile();
        var volume = entity.getVolume();
        var concentration = entity.getConcentration();
        List<ProductVariantReadModel> variantModels = variants == null
                ? List.of()
                : variants.stream().map(ProductVariantReadModel::from).toList();
        boolean inStock = variantModels.isEmpty()
                ? entity.getStockQuantity() > 0
                : variantModels.stream().anyMatch(v -> v.availableStock() > 0);
        return new PerfumeReadModel(
                entity.getId().value(),
                entity.getName(),
                entity.getPrice(),
                profile != null ? profile.topNotes() : null,
                profile != null ? profile.heartNotes() : null,
                profile != null ? profile.baseNotes() : null,
                volume != null ? volume.milliliters() : 0,
                concentration != null ? concentration.name() : null,
                inStock,
                entity.getStockQuantity(),
                entity.getTitleEn(),
                entity.getTitleAr(),
                entity.getSubtitleEn(),
                entity.getSubtitleAr(),
                entity.getFamily(),
                entity.getImageUrl(),
                entity.getLongevity(),
                entity.getSillage(),
                entity.isActive(),
                entity.getRating(),
                entity.getReviewCount(),
                entity.getBottlePrices(),
                variantModels
        );
    }
}
