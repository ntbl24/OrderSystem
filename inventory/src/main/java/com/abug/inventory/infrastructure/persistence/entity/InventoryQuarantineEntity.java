package com.abug.inventory.infrastructure.persistence.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "inventory_checkout_quarantine")
@NoArgsConstructor
public class InventoryQuarantineEntity {
    @Id private UUID id;
    @Column(nullable = false, length = 500) private String source;
    @Column(nullable = false, length = 64) private String payloadHash;
    @Column(nullable = false, length = 100) private String reason;
    @Column(nullable = false) private Instant createdAt;
    private UUID messageId;
    private UUID sagaId;
    private UUID orderId;
    @Column(length = 200) private String operationId;
    public void identify(UUID messageId, UUID sagaId, UUID orderId, String operationId) {
        this.messageId = messageId; this.sagaId = sagaId; this.orderId = orderId; this.operationId = operationId;
    }
    public InventoryQuarantineEntity(UUID id, String source, String payloadHash, String reason, Instant now) {
        this.id = id; this.source = source; this.payloadHash = payloadHash; this.reason = reason; this.createdAt = now;
    }
}
