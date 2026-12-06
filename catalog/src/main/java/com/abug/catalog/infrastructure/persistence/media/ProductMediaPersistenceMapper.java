package com.abug.catalog.infrastructure.persistence.media;

import com.abug.catalog.domain.model.ProductMedia;
import com.abug.catalog.domain.valueobject.MediaId;
import com.abug.catalog.domain.valueobject.MediaReference;
import com.abug.catalog.domain.valueobject.ProductId;
import com.abug.catalog.domain.valueobject.VariantId;

final class ProductMediaPersistenceMapper {
    private ProductMediaPersistenceMapper() {}

    static ProductMedia domain(ProductMediaEntity entity) {
        return ProductMedia.reconstitute(
                MediaId.of(entity.getId()),
                entity.getVersion(),
                ProductId.of(entity.getProductId()),
                entity.getVariantId() == null ? null : VariantId.of(entity.getVariantId()),
                MediaReference.of(entity.getResourceReference(), entity.getUrl()),
                entity.getMediaType(),
                entity.getPosition(),
                entity.isThumbnail()
        );
    }

    static void update(ProductMedia media, ProductMediaEntity entity) {
        entity.apply(media);
    }
}
