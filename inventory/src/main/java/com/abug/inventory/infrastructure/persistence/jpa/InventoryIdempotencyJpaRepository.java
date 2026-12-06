package com.abug.inventory.infrastructure.persistence.jpa;

import com.abug.inventory.infrastructure.persistence.entity.InventoryIdempotencyEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InventoryIdempotencyJpaRepository extends JpaRepository<InventoryIdempotencyEntity, UUID> {
    Optional<InventoryIdempotencyEntity> findByOperationAndReferenceId(String operation, String referenceId);
}

