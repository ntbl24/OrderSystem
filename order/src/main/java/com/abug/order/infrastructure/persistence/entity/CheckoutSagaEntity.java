package com.abug.order.infrastructure.persistence.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.FieldDefaults;

@Entity
@Table(name = "checkout_saga", uniqueConstraints = {
    @UniqueConstraint(name = "uq_checkout_key", columnNames = "request_key"),
    @UniqueConstraint(name = "uq_checkout_active_cart", columnNames = "active_cart_id"),
    @UniqueConstraint(name = "uq_checkout_order", columnNames = "order_id")
}, indexes = @Index(name = "idx_checkout_due", columnList = "next_attempt_at"))
@Getter
@NoArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class CheckoutSagaEntity {
    @Id
    UUID id;
    @Column(name = "request_key", nullable = false, length = 128)
    String key;
    @Column(name = "active_cart_id")
    UUID activeCartId;
    @Column(name = "order_id")
    UUID orderId;
    @Column(nullable = false, columnDefinition = "text")
    String snapshot;
    @Column(name = "next_attempt_at")
    Instant nextAttemptAt;
    UUID leaseToken;
    Instant leaseUntil;
    @Version
    Long version;

    public CheckoutSagaEntity(UUID id, String key, UUID activeCartId, UUID orderId, String snapshot, Instant nextAttemptAt) {
        this.id = id;
        this.key = key;
        this.activeCartId = activeCartId;
        this.orderId = orderId;
        this.snapshot = snapshot;
        this.nextAttemptAt = nextAttemptAt;
    }

    public CheckoutSagaEntity(UUID id, String key) {
        this.id = id;
        this.key = key;
    }

    public void additional(UUID activeCartId, UUID orderId, String snapshot, Instant nextAttemptAt){
        this.activeCartId = activeCartId;
        this.orderId = orderId;
        this.snapshot = snapshot;
        this.nextAttemptAt = nextAttemptAt;
    }

    public void lease(UUID leaseToken, Instant leaseUntil){
        this.leaseToken = leaseToken;
        this.leaseUntil = leaseUntil;
    }

    public void releaseLease(){
        this.leaseToken = null;
        this.leaseUntil = null;
    }
}
