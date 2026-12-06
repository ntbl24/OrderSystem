package com.abug.payment.infrastructure.persistence;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface JpaPaymentRepository extends JpaRepository<PaymentJpaEntity, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from PaymentJpaEntity p where p.id = :id")
    Optional<PaymentJpaEntity> lockById(@Param("id") UUID id);

    Optional<PaymentJpaEntity> findByOrderId(UUID orderId);

    @Query("select distinct p from PaymentJpaEntity p join p.attempts a where a.idempotencyKey = :key")
    Optional<PaymentJpaEntity> findByAttemptIdempotencyKey(@Param("key") String idempotencyKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select distinct p from PaymentJpaEntity p join p.attempts a where a.providerReference = :providerRef")
    Optional<PaymentJpaEntity> lockByAttemptProviderReference(@Param("providerRef") String providerReference);
}
