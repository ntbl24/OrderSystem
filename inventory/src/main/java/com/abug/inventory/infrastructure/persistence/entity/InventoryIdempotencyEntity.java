package com.abug.inventory.infrastructure.persistence.entity;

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

@Entity
@Table(
        name = "inventory_idempotency",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_inventory_idempotency_op_ref",
                columnNames = {"operation", "reference_id"}
        )
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class InventoryIdempotencyEntity {
    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Column(nullable = false, updatable = false, length = 64)
    private String operation;

    @Column(name = "reference_id", nullable = false, updatable = false, length = 128)
    private String referenceId;

    @Column(name = "payload_hash", nullable = false, updatable = false, length = 64)
    private String payloadHash;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public InventoryIdempotencyEntity(UUID id, String operation, String referenceId, String payloadHash, Instant createdAt) {
        this.id = id;
        this.operation = operation;
        this.referenceId = referenceId;
        this.payloadHash = payloadHash;
        this.createdAt = createdAt;
    }
}

