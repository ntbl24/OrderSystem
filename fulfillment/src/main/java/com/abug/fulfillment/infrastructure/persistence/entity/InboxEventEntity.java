package com.abug.fulfillment.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

@Entity
@Table(name = "inbox_event")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class InboxEventEntity {

    @Id
    @Column(name = "message_id", nullable = false, updatable = false)
    private UUID messageId;

    @Column(name = "event_type", nullable = false, length = 128)
    private String eventType;

    @Column(name = "payload_hash", nullable = false, length = 64)
    private String payloadHash;

    @CreationTimestamp
    @Column(name = "received_at", nullable = false, updatable = false)
    private Instant receivedAt;

    public static InboxEventEntity create(UUID messageId, String eventType, String payloadHash) {
        InboxEventEntity entity = new InboxEventEntity();
        entity.messageId = messageId;
        entity.eventType = eventType;
        entity.payloadHash = payloadHash;
        return entity;
    }
}

