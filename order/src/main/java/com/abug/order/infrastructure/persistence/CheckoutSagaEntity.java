package com.abug.order.infrastructure.persistence;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "checkout_saga", uniqueConstraints = {
    @UniqueConstraint(name = "uq_checkout_key", columnNames = "request_key"),
    @UniqueConstraint(name = "uq_checkout_active_cart", columnNames = "active_cart_id"),
    @UniqueConstraint(name = "uq_checkout_order", columnNames = "order_id")
}, indexes = @Index(name = "idx_checkout_due", columnList = "next_attempt_at"))
@Getter
@NoArgsConstructor
public class CheckoutSagaEntity {
    @Id UUID id;
    @Column(name = "request_key", nullable = false, length = 128) String key;
    @Column(name = "active_cart_id") UUID activeCartId;
    @Column(name = "order_id") UUID orderId;
    @Column(nullable = false, columnDefinition = "text") String snapshot;
    @Column(name = "next_attempt_at") Instant nextAttemptAt;
    UUID leaseToken;
    Instant leaseUntil;
    @Version Long version;
}
