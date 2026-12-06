package com.abug.catalog.infrastructure.persistence.integration;

import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.query.Param;

public interface CatalogOutboxRepository extends JpaRepository<CatalogOutboxEntity, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "-2"))
    @Query("""
            SELECT e FROM CatalogOutboxEntity e
            WHERE e.publishedAt IS null
              AND e.failedAt IS null
              AND (e.nextRetryAt IS null OR e.nextRetryAt <= :now)
              AND (e.leaseUntil IS null OR e.leaseUntil <= :now)
            ORDER BY e.createdAt ASC
            """)
    List<CatalogOutboxEntity> claimPendingBatch(@Param("now") Instant now, Pageable pageable);

    @Modifying
    @Query("""
            UPDATE CatalogOutboxEntity e
            SET e.publishedAt = :publishedAt,
                e.lastError = null,
                e.leaseToken = null,
                e.leaseUntil = null
            WHERE e.id = :id
              AND e.leaseToken = :leaseToken
              AND e.publishedAt IS null
            """)
    int markPublishedIfLeaseMatches(
            @Param("id") UUID id,
            @Param("leaseToken") UUID leaseToken,
            @Param("publishedAt") Instant publishedAt);

    @Modifying
    @Query("""
            UPDATE CatalogOutboxEntity e
            SET e.retryCount = :retryCount,
                e.lastError = :lastError,
                e.nextRetryAt = :nextRetryAt,
                e.failedAt = :failedAt,
                e.leaseToken = null,
                e.leaseUntil = null
            WHERE e.id = :id
              AND e.leaseToken = :leaseToken
              AND e.publishedAt IS null
            """)
    int recordFailureIfLeaseMatches(
            @Param("id") UUID id,
            @Param("leaseToken") UUID leaseToken,
            @Param("retryCount") int retryCount,
            @Param("lastError") String lastError,
            @Param("nextRetryAt") Instant nextRetryAt,
            @Param("failedAt") Instant failedAt);
}
