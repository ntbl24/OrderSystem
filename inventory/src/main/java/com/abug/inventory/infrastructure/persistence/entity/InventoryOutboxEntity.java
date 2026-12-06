package com.abug.inventory.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(
        name = "inventory_outbox",
        indexes = @Index(name = "idx_inventory_outbox_published", columnList = "published_at")
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class InventoryOutboxEntity {
    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Version
    private Long version;

    @Column(name = "event_type", nullable = false, length = 100)
    private String eventType;

    @Column(name = "aggregate_id", nullable = false)
    private UUID aggregateId;

    @Column(nullable = false, length = 4000)
    private String payload;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "published_at")
    private Instant publishedAt;

    public static InventoryOutboxEntity create(UUID id, String eventType, UUID aggregateId, String payload, Instant now) {
        InventoryOutboxEntity outbox = new InventoryOutboxEntity();
        outbox.id = id;
        outbox.eventType = eventType;
        outbox.aggregateId = aggregateId;
        outbox.payload = payload;
        outbox.createdAt = now;
        return outbox;
    }

    public void markPublished(Instant at) {
        this.publishedAt = at;
    }
}

