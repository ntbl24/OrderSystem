package com.abug.inventory.infrastructure.persistence.jpa;

import com.abug.inventory.infrastructure.persistence.entity.InventoryItemEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InventoryItemJpaRepository extends JpaRepository<InventoryItemEntity, UUID> {
    Optional<InventoryItemEntity> findBySku(String sku);
    boolean existsBySku(String sku);
}

