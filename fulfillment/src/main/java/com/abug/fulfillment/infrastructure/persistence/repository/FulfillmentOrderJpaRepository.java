package com.abug.fulfillment.infrastructure.persistence.repository;

import com.abug.fulfillment.domain.model.FulfillmentOrderStatus;
import com.abug.fulfillment.infrastructure.persistence.entity.FulfillmentOrderEntity;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FulfillmentOrderJpaRepository extends JpaRepository<FulfillmentOrderEntity, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select fo from FulfillmentOrderEntity fo where fo.id = :id")
    Optional<FulfillmentOrderEntity> lockById(@Param("id") UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select fo from FulfillmentOrderEntity fo where fo.orderId = :orderId")
    List<FulfillmentOrderEntity> lockAllByOrderId(@Param("orderId") UUID orderId);

    Optional<FulfillmentOrderEntity> findByOrderIdAndLocationId(UUID orderId, UUID locationId);

    List<FulfillmentOrderEntity> findByOrderId(UUID orderId);

    @Query("""
            select fo from FulfillmentOrderEntity fo
            where (:status is null or fo.status = :status)
              and (:locationId is null or fo.locationId = :locationId)
            order by fo.createdAt desc
            """)
    Page<FulfillmentOrderEntity> search(
            @Param("status") FulfillmentOrderStatus status,
            @Param("locationId") UUID locationId,
            Pageable pageable);

    List<FulfillmentOrderEntity> findByStatusAndCreatedAtBefore(FulfillmentOrderStatus status, Instant threshold);
}

