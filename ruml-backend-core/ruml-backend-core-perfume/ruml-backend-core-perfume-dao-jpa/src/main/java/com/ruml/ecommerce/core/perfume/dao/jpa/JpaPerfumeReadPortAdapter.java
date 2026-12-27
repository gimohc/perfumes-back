package com.ruml.ecommerce.core.perfume.dao.jpa;

import com.ruml.ecommerce.core.perfume.entity.PerfumeEntity;
import com.ruml.ecommerce.core.perfume.entity.readmodel.PerfumeReadModel;
import com.ruml.ecommerce.core.perfume.identity.PerfumeId;
import com.ruml.ecommerce.core.perfume.port.PerfumeReadPort;
import com.ruml.ecommerce.core.shared.dao.pagination.PaginationMapper;
import com.ruml.ecommerce.core.shared.entity.pagination.PageQuery;
import com.ruml.ecommerce.core.shared.entity.pagination.PageResult;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

@Repository
public class JpaPerfumeReadPortAdapter implements PerfumeReadPort {

    private final PerfumeRepository repository;

    public JpaPerfumeReadPortAdapter(PerfumeRepository repository) {
        this.repository = repository;
    }

    @Override
    public PageResult<PerfumeReadModel> findPerfumes(PageQuery query) {
        Pageable pageable = PaginationMapper.toPageable(query, PaginationMapper.PERFUME_SORT_FIELDS);
        Page<PerfumeEntity> page = repository.findAll(pageable);
        return PaginationMapper.toPageResult(page, JpaPerfumeReadPortAdapter::toReadModel);
    }

    @Override
    public Optional<PerfumeReadModel> findById(PerfumeId id) {
        return repository.findById(id).map(JpaPerfumeReadPortAdapter::toReadModel);
    }

    public static PerfumeReadModel toReadModel(PerfumeEntity entity) {
        var profile = entity.getScentProfile();
        var volume = entity.getVolume();
        var concentration = entity.getConcentration();
        return new PerfumeReadModel(
                entity.getId().value(),
                entity.getName(),
                entity.getPrice(),
                profile != null ? profile.topNotes() : null,
                profile != null ? profile.heartNotes() : null,
                profile != null ? profile.baseNotes() : null,
                volume != null ? volume.milliliters() : 0,
                concentration != null ? concentration.name() : null,
                entity.getStockQuantity() > 0,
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
                entity.getBottlePrices()
        );
    }
}
