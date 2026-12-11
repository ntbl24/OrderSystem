package com.abug.order.infrastructure.persistence.entity;

import com.abug.order.domain.TransactionType;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
        name = "order_transaction",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_order_tx_type_ref", columnNames = {"transaction_type", "reference_id"})
        },
        indexes = {
                @Index(name = "idx_order_tx_order_id", columnList = "order_id")
        }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class OrderTransactionEntity {
    @Id
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private OrderEntity order;

    @Column(name = "payment_id", nullable = false)
    private UUID paymentId;

    @Enumerated(EnumType.STRING)
    @Column(name = "transaction_type", nullable = false, length = 32)
    private TransactionType transactionType;

    @Column(name = "amount", nullable = false)
    private long amount;

    @Column(name = "currency_code", nullable = false, length = 3)
    private String currencyCode;

    @Column(name = "reference_id", nullable = false, length = 128)
    private String referenceId;

    @Column(name = "created_at", updatable = false, nullable = false)
    private Instant createdAt;

    public OrderTransactionEntity(
            UUID id,
            UUID paymentId,
            TransactionType transactionType,
            long amount,
            String currencyCode,
            String referenceId,
            Instant createdAt
    ) {
        this.id = id;
        this.paymentId = paymentId;
        this.transactionType = transactionType;
        this.amount = amount;
        this.currencyCode = currencyCode;
        this.referenceId = referenceId;
        this.createdAt = createdAt;
    }

    void attachTo(OrderEntity order) {
        this.order = order;
    }
}

