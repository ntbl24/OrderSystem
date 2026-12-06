package com.abug.catalog.infrastructure.persistence.variant;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VariantRepository extends JpaRepository<VariantEntity, UUID> {
    List<VariantEntity> findByProductIdOrderByPositionAsc(UUID productId);
    Optional<VariantEntity> findBySku(String sku);
    boolean existsBySku(String sku);
    boolean existsByProductId(UUID productId);
    long countByProductIdAndActiveTrue(UUID productId);
    boolean existsByOptionValueIdsContains(UUID optionValueId);
}
