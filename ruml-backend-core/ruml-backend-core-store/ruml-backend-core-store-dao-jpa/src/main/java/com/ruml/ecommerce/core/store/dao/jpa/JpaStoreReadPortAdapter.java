package com.ruml.ecommerce.core.store.dao.jpa;

import com.ruml.ecommerce.core.store.entity.StoreEntity;
import com.ruml.ecommerce.core.store.entity.readmodel.StoreReadModel;
import com.ruml.ecommerce.core.store.identity.StoreId;
import com.ruml.ecommerce.core.store.port.StoreReadPort;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class JpaStoreReadPortAdapter implements StoreReadPort {

    private final StoreRepository repository;

    public JpaStoreReadPortAdapter(StoreRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<StoreReadModel> findById(StoreId id) {
        return repository.findById(id).map(JpaStoreReadPortAdapter::toReadModel);
    }

    private static StoreReadModel toReadModel(StoreEntity entity) {
        return new StoreReadModel(
                entity.getId().value(),
                entity.getCurrency(),
                entity.getMinimumOrderQuantity(),
                entity.getFreeShippingThreshold(),
                entity.getContactEmail(),
                entity.getContactPhone(),
                entity.getAddressEn(),
                entity.getAddressAr(),
                entity.getDeliveryFees(),
                entity.getWorkingHours(),
                entity.getHolidays(),
                entity.getCliqAlias(),
                entity.getCliqBankEn(),
                entity.getCliqBankAr(),
                entity.getCarFreshenerMoq(),
                entity.getB2bMoq(),
                entity.getFreshenerPrices(),
                entity.getTaxRate(),
                entity.isTaxInclusive(),
                entity.getUsdExchangeRate()
        );
    }
}
