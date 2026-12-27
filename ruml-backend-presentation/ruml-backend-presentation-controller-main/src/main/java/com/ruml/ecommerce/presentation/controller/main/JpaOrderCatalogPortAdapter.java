package com.ruml.ecommerce.presentation.controller.main;

import com.ruml.ecommerce.core.order.port.OrderCatalogPort;
import com.ruml.ecommerce.core.store.dao.jpa.StoreRepository;
import com.ruml.ecommerce.core.store.identity.StoreId;
import com.ruml.ecommerce.core.storefront.dao.BottleRepository;
import com.ruml.ecommerce.core.storefront.dao.CarFreshenerRepository;
import com.ruml.ecommerce.core.storefront.dao.OfferItemRepository;
import com.ruml.ecommerce.core.storefront.dao.OfferRepository;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class JpaOrderCatalogPortAdapter implements OrderCatalogPort {

    private static final String DEFAULT_STORE_ID = "store-uuid-0001";

    private final CarFreshenerRepository carFreshenerRepository;
    private final OfferRepository offerRepository;
    private final OfferItemRepository offerItemRepository;
    private final BottleRepository bottleRepository;
    private final StoreRepository storeRepository;

    public JpaOrderCatalogPortAdapter(
            CarFreshenerRepository carFreshenerRepository,
            OfferRepository offerRepository,
            OfferItemRepository offerItemRepository,
            BottleRepository bottleRepository,
            StoreRepository storeRepository) {
        this.carFreshenerRepository = carFreshenerRepository;
        this.offerRepository = offerRepository;
        this.offerItemRepository = offerItemRepository;
        this.bottleRepository = bottleRepository;
        this.storeRepository = storeRepository;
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

    @Override
    public Optional<StorePricingSnapshot> findDefaultStorePricing() {
        return storeRepository.findById(new StoreId(DEFAULT_STORE_ID))
                .map(s -> new StorePricingSnapshot(
                        s.getCurrency(),
                        s.getFreeShippingThreshold(),
                        s.getDeliveryFees(),
                        s.getTaxRate(),
                        s.isTaxInclusive(),
                        s.getUsdExchangeRate()));
    }
}
