package com.abug.catalog.infrastructure.persistence.variant;

import com.abug.catalog.domain.valueobject.OptionValueId;
import com.abug.catalog.domain.valueobject.Price;
import com.abug.catalog.domain.valueobject.ProductId;
import com.abug.catalog.domain.valueobject.Sku;
import com.abug.catalog.domain.valueobject.VariantId;
import com.abug.catalog.domain.valueobject.Weight;
import com.abug.catalog.domain.model.Variant;
import java.util.stream.Collectors;

final class VariantPersistenceMapper {
    private VariantPersistenceMapper() {}

    static Variant domain(VariantEntity entity) {
        return Variant.reconstitute(
                VariantId.of(entity.getId()),
                entity.getVersion(),
                ProductId.of(entity.getProductId()),
                Sku.of(entity.getSku()),
                entity.getBarcode(),
                entity.getTitle(),
                Price.of(entity.getPrice()),
                entity.isActive(),
                Weight.ofNullable(entity.getWeight()),
                entity.getDimensions(),
                entity.getMaterial(),
                entity.getPosition(),
                entity.getOptionValueIds().stream().map(OptionValueId::of).collect(Collectors.toSet())
        );
    }

    static void update(Variant variant, VariantEntity entity) {
        entity.apply(variant);
    }
}
