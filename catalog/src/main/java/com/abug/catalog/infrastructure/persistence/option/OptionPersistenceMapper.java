package com.abug.catalog.infrastructure.persistence.option;

import com.abug.catalog.domain.model.OptionValue;
import com.abug.catalog.domain.model.ProductOption;
import com.abug.catalog.domain.valueobject.OptionId;
import com.abug.catalog.domain.valueobject.OptionValueId;
import com.abug.catalog.domain.valueobject.ProductId;

final class OptionPersistenceMapper {
    private OptionPersistenceMapper() {}

    static ProductOption domain(CatalogOptionEntity entity) {
        return ProductOption.reconstitute(
                OptionId.of(entity.getId()),
                entity.getVersion(),
                ProductId.of(entity.getProductId()),
                entity.getName(),
                entity.getPosition(),
                entity.getValues().stream()
                        .map(value -> new OptionValue(
                                OptionValueId.of(value.getId()),
                                value.getValue(),
                                value.getPosition()))
                        .toList()
        );
    }

    static void update(ProductOption option, CatalogOptionEntity entity) {
        entity.apply(option);
    }
}
