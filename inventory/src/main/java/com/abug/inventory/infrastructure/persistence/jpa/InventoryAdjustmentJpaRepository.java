package com.abug.inventory.infrastructure.persistence.jpa;

import com.abug.inventory.infrastructure.persistence.entity.InventoryAdjustmentEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InventoryAdjustmentJpaRepository extends JpaRepository<InventoryAdjustmentEntity, UUID> {
    List<InventoryAdjustmentEntity> findByInventoryItemIdOrderByCreatedAtDesc(UUID inventoryItemId);
    List<InventoryAdjustmentEntity> findByInventoryItemIdAndLocationIdOrderByCreatedAtDesc(UUID inventoryItemId, UUID locationId);
    List<InventoryAdjustmentEntity> findByReferenceIdOrderByCreatedAtDesc(String referenceId);
}

