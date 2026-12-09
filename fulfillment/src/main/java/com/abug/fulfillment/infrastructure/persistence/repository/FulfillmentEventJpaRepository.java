package com.abug.fulfillment.infrastructure.persistence.repository;

import com.abug.fulfillment.infrastructure.persistence.entity.FulfillmentEventEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FulfillmentEventJpaRepository extends JpaRepository<FulfillmentEventEntity, UUID> {
    List<FulfillmentEventEntity> findByFulfillmentIdOrderByHappenedAtAsc(UUID fulfillmentId);
    boolean existsByProviderIdAndProviderEventId(String providerId, String providerEventId);
}

