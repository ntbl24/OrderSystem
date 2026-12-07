package com.abug.cart.application.port.out;

import com.abug.cart.domain.valueobject.ProductId;
import com.abug.cart.domain.valueobject.VariantId;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;

public interface ProductCatalogPort {
    Optional<VariantSnapshot> findVariantById(VariantId variantId);

    Map<VariantId, VariantSnapshot> findVariantsByIds(Collection<VariantId> variantIds);

    record VariantSnapshot(
            VariantId variantId,
            ProductId productId,
            String title,
            String sku,
            String thumbnail,
            Map<String, String> variantOptions,
            long unitPrice,
            boolean active
    ) {}
}
