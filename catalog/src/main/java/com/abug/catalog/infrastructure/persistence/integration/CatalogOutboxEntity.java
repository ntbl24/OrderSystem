package com.abug.catalog.infrastructure.persistence.integration;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

@Entity
@Table(name = "catalog_outbox", indexes = {
        @Index(name = "idx_catalog_outbox_pending", columnList = "published_at, failed_at, next_retry_at, lease_until, created_at")
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CatalogOutboxEntity {
    @Id
    private UUID id;

    @Version
    private Long version;

    @Column(nullable = false)
    private String eventType;

    @Column(nullable = false)
    private UUID aggregateId;

    @Column(nullable = false, length = 4000)
    private String payload;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "published_at")
    private Instant publishedAt;

    @Column(name = "retry_count", nullable = false)
    private int retryCount;

    @Column(name = "next_retry_at")
    private Instant nextRetryAt;

    @Column(name = "failed_at")
    private Instant failedAt;

    @Column(name = "last_error", length = 1000)
    private String lastError;

    @Column(name = "lease_token")
    private UUID leaseToken;

    @Column(name = "lease_until")
    private Instant leaseUntil;

    public static CatalogOutboxEntity create(UUID id, String eventType, UUID aggregateId, String payload) {
        CatalogOutboxEntity outbox = new CatalogOutboxEntity();
        outbox.id = id;
        outbox.eventType = eventType;
        outbox.aggregateId = aggregateId;
        outbox.payload = payload;
        outbox.retryCount = 0;
        return outbox;
    }

    public void claim(UUID leaseToken, Instant leaseUntil) {
        this.leaseToken = leaseToken;
        this.leaseUntil = leaseUntil;
    }

    public void markPublished(Instant at) {
        this.publishedAt = at;
        this.lastError = null;
        this.leaseToken = null;
        this.leaseUntil = null;
    }

    public void recordFailure(String error, Instant now, int maxRetries) {
        this.retryCount++;
        this.lastError = error != null && error.length() > 1000 ? error.substring(0, 1000) : error;
        this.leaseToken = null;
        this.leaseUntil = null;
        if (this.retryCount >= maxRetries) {
            this.failedAt = now;
            this.nextRetryAt = null;
        } else {
            long backoffSeconds = Math.min(300L, 5L * (1L << Math.min(6, this.retryCount - 1)));
            this.nextRetryAt = now.plusSeconds(backoffSeconds);
        }
    }
}
