package com.abug.payment.infrastructure.persistence;

import com.abug.payment.domain.RefundStatus;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
        name = "refund",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_refund_idem_key", columnNames = {"idempotency_key"})
        },
        indexes = {
                @Index(name = "idx_refund_payment_id", columnList = "payment_id")
        }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RefundEntity {
    @Id
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "payment_id", nullable = false)
    private PaymentJpaEntity payment;

    @Column(name = "transaction_id")
    private UUID transactionId;

    @Column(name = "amount", nullable = false)
    private long amount;

    @Column(name = "reason", length = 500)
    private String reason;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private RefundStatus status;

    @Column(name = "provider_refund_id", length = 128)
    private String providerRefundId;

    @Column(name = "idempotency_key", nullable = false, length = 128)
    private String idempotencyKey;

    @Column(name = "created_at", updatable = false, nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    RefundEntity(
            UUID id,
            UUID transactionId,
            long amount,
            String reason,
            RefundStatus status,
            String providerRefundId,
            String idempotencyKey,
            Instant createdAt,
            Instant updatedAt
    ) {
        this.id = id;
        this.transactionId = transactionId;
        this.amount = amount;
        this.reason = reason;
        this.status = status;
        this.providerRefundId = providerRefundId;
        this.idempotencyKey = idempotencyKey;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    void attachTo(PaymentJpaEntity payment) {
        this.payment = payment;
    }

    void updateFrom(RefundEntity source) {
        this.status = source.status;
        this.providerRefundId = source.providerRefundId;
        this.updatedAt = source.updatedAt;
    }
}

