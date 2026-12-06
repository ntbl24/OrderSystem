package com.abug.payment.infrastructure.persistence;

import com.abug.payment.domain.TransactionStatus;
import com.abug.payment.domain.TransactionType;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
        name = "payment_transaction",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_payment_tx_idem_key", columnNames = {"idempotency_key"})
        },
        indexes = {
                @Index(name = "idx_payment_tx_payment_id", columnList = "payment_id")
        }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PaymentTransactionEntity {
    @Id
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "payment_id", nullable = false)
    private PaymentJpaEntity payment;

    @Column(name = "attempt_id")
    private UUID attemptId;

    @Enumerated(EnumType.STRING)
    @Column(name = "transaction_type", nullable = false, length = 32)
    private TransactionType transactionType;

    @Column(name = "amount", nullable = false)
    private long amount;

    @Column(name = "provider_transaction_id", length = 128)
    private String providerTransactionId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private TransactionStatus status;

    @Column(name = "idempotency_key", nullable = false, length = 128)
    private String idempotencyKey;

    @Column(name = "created_at", updatable = false, nullable = false)
    private Instant createdAt;

    PaymentTransactionEntity(
            UUID id,
            UUID attemptId,
            TransactionType transactionType,
            long amount,
            String providerTransactionId,
            TransactionStatus status,
            String idempotencyKey,
            Instant createdAt
    ) {
        this.id = id;
        this.attemptId = attemptId;
        this.transactionType = transactionType;
        this.amount = amount;
        this.providerTransactionId = providerTransactionId;
        this.status = status;
        this.idempotencyKey = idempotencyKey;
        this.createdAt = createdAt;
    }

    void attachTo(PaymentJpaEntity payment) {
        this.payment = payment;
    }
}

