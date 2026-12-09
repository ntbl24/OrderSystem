package com.abug.fulfillment.infrastructure.persistence.repository;

import com.abug.fulfillment.infrastructure.persistence.entity.FulfillmentHoldEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FulfillmentHoldJpaRepository extends JpaRepository<FulfillmentHoldEntity, UUID> {
    List<FulfillmentHoldEntity> findByFulfillmentOrderIdOrderByCreatedAtDesc(UUID fulfillmentOrderId);
    boolean existsByFulfillmentOrderIdAndReleasedAtIsNull(UUID fulfillmentOrderId);
    Optional<FulfillmentHoldEntity> findByIdAndFulfillmentOrderId(UUID id, UUID fulfillmentOrderId);
}

