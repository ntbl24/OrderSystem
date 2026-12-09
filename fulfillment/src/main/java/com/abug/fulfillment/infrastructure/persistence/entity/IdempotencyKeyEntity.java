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
        name = "idempotency_key",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_fulfillment_idempotency_op_key", columnNames = {"operation", "request_key"})
        }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class IdempotencyKeyEntity {

    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Column(nullable = false, length = 100)
    private String operation;

    @Column(name = "request_key", nullable = false, length = 128)
    private String requestKey;

    @Column(name = "payload_hash", nullable = false, length = 64)
    private String payloadHash;

    @Column(name = "response_status", nullable = false)
    private int responseStatus;

    @Column(name = "response_body", columnDefinition = "TEXT")
    private String responseBody;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public static IdempotencyKeyEntity create(
            String operation,
            String requestKey,
            String payloadHash,
            int responseStatus,
            String responseBody) {
        IdempotencyKeyEntity entity = new IdempotencyKeyEntity();
        entity.id = UUID.randomUUID();
        entity.operation = operation;
        entity.requestKey = requestKey;
        entity.payloadHash = payloadHash;
        entity.responseStatus = responseStatus;
        entity.responseBody = responseBody;
        return entity;
    }
}

