package com.abug.payment.infrastructure.persistence;

import com.abug.payment.domain.AttemptStatus;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
        name = "payment_attempt",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_payment_attempt_idem_key", columnNames = {"idempotency_key"}),
                @UniqueConstraint(name = "uq_payment_attempt_provider_ref", columnNames = {"provider_reference"})
        },
        indexes = {
                @Index(name = "idx_payment_attempt_payment_id", columnList = "payment_id")
        }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PaymentAttemptEntity {
    @Id
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "payment_id", nullable = false)
    private PaymentJpaEntity payment;

    @Column(name = "provider", nullable = false, length = 32)
    private String provider;

    @Column(name = "provider_reference", length = 128)
    private String providerReference;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private AttemptStatus status;

    @Column(name = "idempotency_key", nullable = false, length = 128)
    private String idempotencyKey;

    @Column(name = "checkout_url", length = 2048)
    private String checkoutUrl;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Column(name = "created_at", updatable = false, nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    PaymentAttemptEntity(
            UUID id,
            String provider,
            String providerReference,
            AttemptStatus status,
            String idempotencyKey,
            String checkoutUrl,
            Instant expiresAt,
            Instant createdAt,
            Instant updatedAt
    ) {
        this.id = id;
        this.provider = provider;
        this.providerReference = providerReference;
        this.status = status;
        this.idempotencyKey = idempotencyKey;
        this.checkoutUrl = checkoutUrl;
        this.expiresAt = expiresAt;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    void attachTo(PaymentJpaEntity payment) {
        this.payment = payment;
    }

    void updateFrom(PaymentAttemptEntity source) {
        this.providerReference = source.providerReference;
        this.status = source.status;
        this.checkoutUrl = source.checkoutUrl;
        this.expiresAt = source.expiresAt;
        this.updatedAt = source.updatedAt;
    }
}

