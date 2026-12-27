package com.ruml.ecommerce.core.storefront.entity;

import java.io.Serializable;
import java.util.Objects;

public class OfferItemId implements Serializable {

    private String offerId;
    private String variantId;

    public OfferItemId() {}

    public OfferItemId(String offerId, String variantId) {
        this.offerId = offerId;
        this.variantId = variantId;
    }

    public String getOfferId() { return offerId; }
    public String getVariantId() { return variantId; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof OfferItemId that)) return false;
        return Objects.equals(offerId, that.offerId) && Objects.equals(variantId, that.variantId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(offerId, variantId);
    }
}
