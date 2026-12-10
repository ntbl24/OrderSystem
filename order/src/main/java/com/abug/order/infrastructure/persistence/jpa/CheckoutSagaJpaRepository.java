package com.abug.order.infrastructure.persistence.jpa;

import com.abug.order.infrastructure.persistence.entity.CheckoutSagaEntity;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;

public interface CheckoutSagaJpaRepository extends JpaRepository<CheckoutSagaEntity, UUID> {
    Optional<CheckoutSagaEntity> findByKey(String key);
    Optional<CheckoutSagaEntity> findByOrderId(UUID orderId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from CheckoutSagaEntity s where s.id = :id")
    Optional<CheckoutSagaEntity> lockById(UUID id);

    @Query("select s.id from CheckoutSagaEntity s where s.nextAttemptAt <= :now and (s.leaseUntil is null or s.leaseUntil <= :now) order by s.nextAttemptAt, s.id")
    List<UUID> due(Instant now, Pageable page);
}
