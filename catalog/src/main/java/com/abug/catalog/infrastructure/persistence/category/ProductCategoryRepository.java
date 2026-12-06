package com.abug.catalog.infrastructure.persistence.category;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductCategoryRepository extends JpaRepository<ProductCategoryEntity, UUID> {
    boolean existsByProductIdAndCategoryId(UUID productId, UUID categoryId);
    List<ProductCategoryEntity> findByProductId(UUID productId);
    List<ProductCategoryEntity> findByCategoryId(UUID categoryId);
    void deleteByProductIdAndCategoryId(UUID productId, UUID categoryId);
}
