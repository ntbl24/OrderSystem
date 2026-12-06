package com.abug.inventory.infrastructure.persistence.jpa;

import com.abug.inventory.infrastructure.persistence.entity.InventoryOutboxEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InventoryOutboxJpaRepository extends JpaRepository<InventoryOutboxEntity, UUID> {
    List<InventoryOutboxEntity> findTop100ByPublishedAtIsNullOrderByCreatedAtAsc();
}

