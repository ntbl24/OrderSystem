package com.abug.fulfillment.infrastructure.persistence.entity;

import com.abug.fulfillment.domain.model.EventSource;
import com.abug.fulfillment.domain.model.TrackingStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

@Entity
@Table(
        name = "fulfillment_event",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_fulfillment_event_provider_event", columnNames = {"provider_id", "provider_event_id"})
        },
        indexes = {
                @Index(name = "idx_fulfillment_event_fulfillment_id", columnList = "fulfillment_id, happened_at")
        }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class FulfillmentEventEntity {

    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Column(name = "fulfillment_id", nullable = false, updatable = false)
    private UUID fulfillmentId;

    @Column(name = "provider_id", nullable = false, length = 64)
    private String providerId;

    @Column(name = "event_type", nullable = false, length = 64)
    private String eventType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private TrackingStatus status;

    @Column(length = 500)
    private String description;

    @Column(name = "location_text", length = 255)
    private String locationText;

    @Column(name = "happened_at", nullable = false)
    private Instant happenedAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private EventSource source;

    @Column(name = "provider_event_id", length = 128)
    private String providerEventId;

    @Column(name = "raw_payload", columnDefinition = "TEXT")
    private String rawPayload;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public static FulfillmentEventEntity create(
            UUID fulfillmentId,
            String providerId,
            String eventType,
            TrackingStatus status,
            String description,
            String locationText,
            Instant happenedAt,
            EventSource source,
            String providerEventId,
            String rawPayload) {
        FulfillmentEventEntity entity = new FulfillmentEventEntity();
        entity.id = UUID.randomUUID();
        entity.fulfillmentId = fulfillmentId;
        entity.providerId = providerId;
        entity.eventType = eventType;
        entity.status = status;
        entity.description = description;
        entity.locationText = locationText;
        entity.happenedAt = happenedAt != null ? happenedAt : Instant.now();
        entity.source = source;
        entity.providerEventId = providerEventId;
        entity.rawPayload = rawPayload;
        return entity;
    }
}

