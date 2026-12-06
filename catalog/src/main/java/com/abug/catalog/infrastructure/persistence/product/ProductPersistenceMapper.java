package com.abug.catalog.infrastructure.persistence.product;

import com.abug.catalog.domain.model.Product;
import com.abug.catalog.domain.valueobject.Handle;
import com.abug.catalog.domain.valueobject.ProductId;

final class ProductPersistenceMapper {
    private ProductPersistenceMapper() {}

    static Product domain(ProductEntity entity) {
        return Product.reconstitute(
                ProductId.of(entity.getId()),
                entity.getVersion(),
                entity.getTitle(),
                Handle.of(entity.getHandle()),
                entity.getSubtitle(),
                entity.getDescription(),
                entity.getBrand(),
                entity.getThumbnailUrl(),
                entity.getStatus(),
                entity.getPublishedAt(),
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }

    static ProductEntity entity(Product product) {
        ProductEntity entity = new ProductEntity();
        entity.apply(product);
        return entity;
    }

    static void update(Product product, ProductEntity entity) {
        entity.apply(product);
    }
}
