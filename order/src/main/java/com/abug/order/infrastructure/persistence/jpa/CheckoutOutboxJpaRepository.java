package com.abug.order.infrastructure.persistence.jpa;

import com.abug.order.infrastructure.persistence.entity.CheckoutOutboxEntity;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.*;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;

public interface CheckoutOutboxJpaRepository extends JpaRepository<CheckoutOutboxEntity,UUID> {
    Optional<CheckoutOutboxEntity> findByOperationId(String operationId);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from CheckoutOutboxEntity e where e.id=:id")
    Optional<CheckoutOutboxEntity> lockById(UUID id);

    @Query("select e.id from CheckoutOutboxEntity e where e.publishedAt is null and e.availableAt <= :now and (e.leaseUntil is null or e.leaseUntil<=:now) order by e.availableAt,e.id")
    List<UUID> due(Instant now,Pageable page);
}
