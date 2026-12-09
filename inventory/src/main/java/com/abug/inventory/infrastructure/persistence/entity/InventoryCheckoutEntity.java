package com.abug.inventory.infrastructure.persistence.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** A permanent reference tombstone: compensation may precede reservation. */
@Entity
@Table(name = "inventory_checkout")
@Getter
@NoArgsConstructor
public class InventoryCheckoutEntity {
    public static final String STATE_NEW = "NEW";
    public static final String STATE_HELD = "HELD";
    public static final String STATE_RELEASED = "RELEASED";
    public static final String STATE_FULFILLED = "FULFILLED";
    public static final String STATE_REJECTED = "REJECTED";
    public static final String STATE_EXPIRED = "EXPIRED";

    @Id private UUID orderId;
    @Column(nullable = false, unique = true) private UUID sagaId;
    @Column(nullable = false, length = 24) private String state;
    private Instant expiresAt;
    private String reserveOperationId;

    public InventoryCheckoutEntity(UUID orderId, UUID sagaId) {
        this.orderId = orderId;
        this.sagaId = sagaId;
        this.state = STATE_NEW;
    }

    public void reserved(Instant expiresAt, String operationId) {
        this.state = STATE_HELD;
        this.expiresAt = expiresAt;
        this.reserveOperationId = operationId;
    }

    public void transition(String state) {
        this.state = state;
    }
}
