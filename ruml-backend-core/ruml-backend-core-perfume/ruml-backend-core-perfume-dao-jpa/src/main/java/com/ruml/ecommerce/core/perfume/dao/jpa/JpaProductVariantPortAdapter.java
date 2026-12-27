package com.ruml.ecommerce.core.perfume.dao.jpa;

import com.ruml.ecommerce.core.perfume.entity.ProductVariantEntity;
import com.ruml.ecommerce.core.perfume.port.ProductVariantPort;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class JpaProductVariantPortAdapter implements ProductVariantPort {

    private final ProductVariantRepository repository;

    public JpaProductVariantPortAdapter(ProductVariantRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<ProductVariantEntity> findById(String id) {
        return repository.findById(id);
    }

    @Override
    public Optional<ProductVariantEntity> findBySku(String sku) {
        return repository.findBySku(sku);
    }

    @Override
    public List<ProductVariantEntity> findActiveByPerfumeId(String perfumeId) {
        return repository.findByPerfumeIdAndIsActiveTrueOrderByPriceJodAsc(perfumeId);
    }

    @Override
    public Optional<ProductVariantEntity> findActiveByPerfumeIdAndBottleId(String perfumeId, String bottleId) {
        return repository.findByPerfumeIdAndBottleIdAndIsActiveTrue(perfumeId, bottleId);
    }

    @Override
    public Optional<String> findActiveIdByPerfumeIdAndBottleId(String perfumeId, String bottleId) {
        return repository.findActiveIdByPerfumeIdAndBottleId(perfumeId, bottleId);
    }

    @Override
    public List<ProductVariantEntity> findAllByIdInForUpdate(Collection<String> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        List<String> sortedIds = ids.stream().distinct().sorted().toList();
        return repository.findAllByIdInForUpdate(sortedIds);
    }

    @Override
    public Optional<ProductVariantEntity> findByIdForUpdate(String id) {
        return repository.findByIdForUpdate(id);
    }

    @Override
    public ProductVariantEntity save(ProductVariantEntity variant) {
        return repository.save(variant);
    }
}
