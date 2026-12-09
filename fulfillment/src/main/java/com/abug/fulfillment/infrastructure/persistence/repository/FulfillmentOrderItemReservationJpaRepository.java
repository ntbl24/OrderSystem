package com.abug.fulfillment.infrastructure.persistence.repository;

import com.abug.fulfillment.infrastructure.persistence.entity.FulfillmentOrderItemReservationEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FulfillmentOrderItemReservationJpaRepository extends JpaRepository<FulfillmentOrderItemReservationEntity, UUID> {
    List<FulfillmentOrderItemReservationEntity> findByFulfillmentOrderItemId(UUID fulfillmentOrderItemId);
    List<FulfillmentOrderItemReservationEntity> findByFulfillmentOrderItemIdIn(List<UUID> fulfillmentOrderItemIds);
}

