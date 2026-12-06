package com.abug.inventory.infrastructure.persistence.jpa;

import com.abug.inventory.infrastructure.persistence.entity.VariantInventoryItemEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VariantInventoryItemJpaRepository extends JpaRepository<VariantInventoryItemEntity, UUID> {
    List<VariantInventoryItemEntity> findByVariantId(UUID variantId);
    List<VariantInventoryItemEntity> findByInventoryItemId(UUID inventoryItemId);
    boolean existsByVariantIdAndInventoryItemId(UUID variantId, UUID inventoryItemId);
}

