package com.abug.fulfillment.infrastructure.persistence.repository;

import com.abug.fulfillment.infrastructure.persistence.entity.FulfillmentItemEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FulfillmentItemJpaRepository extends JpaRepository<FulfillmentItemEntity, UUID> {
    List<FulfillmentItemEntity> findByFulfillmentId(UUID fulfillmentId);
    List<FulfillmentItemEntity> findByFulfillmentIdIn(List<UUID> fulfillmentIds);
}

