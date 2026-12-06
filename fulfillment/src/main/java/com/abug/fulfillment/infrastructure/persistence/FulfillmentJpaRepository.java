package com.abug.fulfillment.infrastructure.persistence;

import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;
import java.util.*;

public interface FulfillmentJpaRepository extends JpaRepository<FulfillmentEntity, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from FulfillmentEntity e where e.id = :id")
    Optional<FulfillmentEntity> lockById(@Param("id") UUID id);

    Optional<FulfillmentEntity> findByOrderId(UUID orderId);

    Optional<FulfillmentEntity> findByTrackingNumber(String trackingNumber);
}
