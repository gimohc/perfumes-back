package com.ruml.ecommerce.presentation.controller.main;

import com.ruml.ecommerce.core.order.port.OrderCatalogPort;
import com.ruml.ecommerce.core.storefront.dao.BottleRepository;
import com.ruml.ecommerce.core.storefront.dao.CarFreshenerRepository;
import com.ruml.ecommerce.core.storefront.dao.OfferItemRepository;
import com.ruml.ecommerce.core.storefront.dao.OfferRepository;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class JpaOrderCatalogPortAdapter implements OrderCatalogPort {

    private final CarFreshenerRepository carFreshenerRepository;
    private final OfferRepository offerRepository;
    private final OfferItemRepository offerItemRepository;
    private final BottleRepository bottleRepository;

    public JpaOrderCatalogPortAdapter(
            CarFreshenerRepository carFreshenerRepository,
            OfferRepository offerRepository,
            OfferItemRepository offerItemRepository,
            BottleRepository bottleRepository) {
        this.carFreshenerRepository = carFreshenerRepository;
        this.offerRepository = offerRepository;
        this.offerItemRepository = offerItemRepository;
        this.bottleRepository = bottleRepository;
    }

    @Override
    public Optional<CarFreshenerSnapshot> findCarFreshenerById(String id) {
        return carFreshenerRepository.findById(id)
                .map(e -> new CarFreshenerSnapshot(
                        e.getId(), e.getPrice(), e.getMoq(), e.getStockQuantity(), e.isActive()));
    }

    @Override
    public Optional<OfferSnapshot> findOfferById(String id) {
        return offerRepository.findById(id).map(offer -> {
            List<OfferItemSnapshot> items = offerItemRepository.findByOfferId(offer.getId()).stream()
                    .map(i -> new OfferItemSnapshot(i.getVariantId(), i.getQuantity()))
                    .toList();
            return new OfferSnapshot(offer.getId(), offer.getPrice(), offer.isActive(), items);
        });
    }

    @Override
    public boolean bottleExists(String bottleId) {
        return bottleRepository.existsById(bottleId);
    }
}
