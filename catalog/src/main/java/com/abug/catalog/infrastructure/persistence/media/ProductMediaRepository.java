package com.abug.catalog.infrastructure.persistence.media;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductMediaRepository extends JpaRepository<ProductMediaEntity, UUID> {
    List<ProductMediaEntity> findByProductIdOrderByPositionAsc(UUID productId);
    List<ProductMediaEntity> findByVariantIdOrderByPositionAsc(UUID variantId);
}
