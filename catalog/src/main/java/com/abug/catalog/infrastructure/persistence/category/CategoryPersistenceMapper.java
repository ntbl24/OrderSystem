package com.abug.catalog.infrastructure.persistence.category;

import com.abug.catalog.domain.model.Category;
import com.abug.catalog.domain.valueobject.CategoryId;
import com.abug.catalog.domain.valueobject.Handle;

final class CategoryPersistenceMapper {
    private CategoryPersistenceMapper() {}

    static Category domain(CategoryEntity entity) {
        return Category.reconstitute(
                CategoryId.of(entity.getId()),
                entity.getVersion(),
                entity.getName(),
                Handle.of(entity.getHandle()),
                entity.getDescription(),
                entity.getParentId() == null ? null : CategoryId.of(entity.getParentId()),
                entity.isActive()
        );
    }

    static void update(Category category, CategoryEntity entity) {
        entity.apply(category);
    }
}
