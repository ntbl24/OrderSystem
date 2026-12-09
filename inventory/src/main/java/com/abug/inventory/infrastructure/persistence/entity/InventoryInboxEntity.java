package com.abug.inventory.infrastructure.persistence.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
import lombok.NoArgsConstructor;
import lombok.Getter;

@Entity
@Table(name = "inventory_checkout_inbox", uniqueConstraints = @UniqueConstraint(columnNames = "operation_id"))
@NoArgsConstructor
@Getter
public class InventoryInboxEntity {
    @Id private UUID messageId;
    @Column(name = "operation_id", nullable = false, length = 200) private String operationId;
    @Column(nullable = false, length = 64) private String fingerprint;
    @Column(nullable = false) private Instant receivedAt;
    public InventoryInboxEntity(UUID messageId, String operationId, String fingerprint, Instant now) {
        this.messageId = messageId;
        this.operationId = operationId;
        this.fingerprint = fingerprint;
        this.receivedAt = now;
    }
}
