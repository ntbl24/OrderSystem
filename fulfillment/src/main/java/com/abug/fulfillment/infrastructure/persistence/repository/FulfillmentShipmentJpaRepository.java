package com.abug.fulfillment.infrastructure.persistence.repository;

import com.abug.fulfillment.domain.model.FulfillmentStatus;
import com.abug.fulfillment.domain.model.InventorySyncStatus;
import com.abug.fulfillment.infrastructure.persistence.entity.FulfillmentShipmentEntity;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FulfillmentShipmentJpaRepository extends JpaRepository<FulfillmentShipmentEntity, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select f from FulfillmentShipmentEntity f where f.id = :id")
    Optional<FulfillmentShipmentEntity> lockById(@Param("id") UUID id);

    List<FulfillmentShipmentEntity> findByFulfillmentOrderIdOrderByCreatedAtAsc(UUID fulfillmentOrderId);

    List<FulfillmentShipmentEntity> findByOrderIdOrderByCreatedAtAsc(UUID orderId);

    Optional<FulfillmentShipmentEntity> findByProviderReference(String providerReference);

    Optional<FulfillmentShipmentEntity> findByTrackingNumber(String trackingNumber);

    List<FulfillmentShipmentEntity> findByStatusAndInventorySyncStatusIn(
            FulfillmentStatus status,
            Collection<InventorySyncStatus> syncStatuses);

    List<FulfillmentShipmentEntity> findByStatusAndCreatedAtBefore(FulfillmentStatus status, Instant threshold);
}

