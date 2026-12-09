package com.abug.fulfillment.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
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
        name = "webhook_receipt",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_webhook_provider_event", columnNames = {"provider_id", "provider_event_id"})
        }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class WebhookReceiptEntity {

    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Column(name = "provider_id", nullable = false, length = 64)
    private String providerId;

    @Column(name = "provider_event_id", nullable = false, length = 128)
    private String providerEventId;

    @Column(name = "payload_hash", nullable = false, length = 64)
    private String payloadHash;

    @Column(nullable = false, length = 32)
    private String status;

    @CreationTimestamp
    @Column(name = "received_at", nullable = false, updatable = false)
    private Instant receivedAt;

    public static WebhookReceiptEntity create(
            String providerId,
            String providerEventId,
            String payloadHash,
            String status) {
        WebhookReceiptEntity entity = new WebhookReceiptEntity();
        entity.id = UUID.randomUUID();
        entity.providerId = providerId;
        entity.providerEventId = providerEventId;
        entity.payloadHash = payloadHash;
        entity.status = status;
        return entity;
    }
}

