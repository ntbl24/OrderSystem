package com.abug.fulfillment.infrastructure.persistence.repository;

import com.abug.fulfillment.infrastructure.persistence.entity.OutboxEventEntity;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OutboxEventJpaRepository extends JpaRepository<OutboxEventEntity, UUID> {

    @Query("""
            select o.id from OutboxEventEntity o
            where o.publishedAt is null
              and o.quarantined = false
              and o.nextAttemptAt <= :now
              and (o.leaseUntil is null or o.leaseUntil <= :now)
            order by o.createdAt asc
            """)
    List<UUID> findDueIds(@Param("now") Instant now, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from OutboxEventEntity o where o.id = :id")
    Optional<OutboxEventEntity> lockById(@Param("id") UUID id);

    long countByPublishedAtIsNullAndQuarantinedFalse();

    long countByQuarantinedTrue();
}

