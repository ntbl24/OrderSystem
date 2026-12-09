package com.abug.fulfillment.infrastructure.persistence.repository;

import com.abug.fulfillment.infrastructure.persistence.entity.FulfillmentOrderItemEntity;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FulfillmentOrderItemJpaRepository extends JpaRepository<FulfillmentOrderItemEntity, UUID> {

    List<FulfillmentOrderItemEntity> findByFulfillmentOrderId(UUID fulfillmentOrderId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from FulfillmentOrderItemEntity i where i.fulfillmentOrderId = :foId")
    List<FulfillmentOrderItemEntity> lockByFulfillmentOrderId(@Param("foId") UUID fulfillmentOrderId);
}

