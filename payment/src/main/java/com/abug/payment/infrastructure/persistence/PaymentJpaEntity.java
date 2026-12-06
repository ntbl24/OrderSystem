package com.abug.payment.infrastructure.persistence;

import com.abug.payment.domain.PaymentStatus;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(
        name = "payment",
        indexes = {
                @Index(name = "idx_payment_order_id", columnList = "order_id")
        }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PaymentJpaEntity {
    @Id
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "order_id", nullable = false)
    private UUID orderId;

    @Column(name = "user_id")
    private UUID userId;

    @Column(name = "amount", nullable = false)
    private long amount;

    @Column(name = "currency_code", nullable = false, length = 3)
    private String currencyCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private PaymentStatus status;

    @Column(name = "captured_amount", nullable = false)
    private long capturedAmount;

    @Column(name = "refunded_amount", nullable = false)
    private long refundedAmount;

    @Version
    @Column(name = "row_version", nullable = false)
    private Long rowVersion;

    @Column(name = "created_at", updatable = false, nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @OneToMany(mappedBy = "payment", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("createdAt ASC, id ASC")
    private List<PaymentAttemptEntity> attempts = new ArrayList<>();

    @OneToMany(mappedBy = "payment", cascade = CascadeType.ALL)
    @OrderBy("createdAt ASC, id ASC")
    private List<PaymentTransactionEntity> transactions = new ArrayList<>();

    @OneToMany(mappedBy = "payment", cascade = CascadeType.ALL)
    @OrderBy("createdAt ASC, id ASC")
    private List<RefundEntity> refunds = new ArrayList<>();

    PaymentJpaEntity(
            UUID id,
            UUID orderId,
            UUID userId,
            long amount,
            String currencyCode,
            PaymentStatus status,
            long capturedAmount,
            long refundedAmount,
            Instant createdAt,
            Instant updatedAt
    ) {
        this.id = id;
        this.orderId = orderId;
        this.userId = userId;
        this.amount = amount;
        this.currencyCode = currencyCode;
        this.createdAt = createdAt;
        updateMutable(status, capturedAmount, refundedAmount, updatedAt);
    }

    void updateMutable(PaymentStatus status, long capturedAmount, long refundedAmount, Instant updatedAt) {
        this.status = status;
        this.capturedAmount = capturedAmount;
        this.refundedAmount = refundedAmount;
        this.updatedAt = updatedAt;
    }

    void syncAttempts(List<PaymentAttemptEntity> latestAttempts) {
        var byId = this.attempts.stream().collect(java.util.stream.Collectors.toMap(PaymentAttemptEntity::getId, a -> a));
        for (PaymentAttemptEntity candidate : latestAttempts) {
            PaymentAttemptEntity existing = byId.get(candidate.getId());
            if (existing == null) {
                candidate.attachTo(this);
                this.attempts.add(candidate);
            } else {
                existing.updateFrom(candidate);
            }
        }
    }

    void appendTransactions(List<PaymentTransactionEntity> latestTransactions) {
        var existingIds = this.transactions.stream().map(PaymentTransactionEntity::getId).collect(java.util.stream.Collectors.toSet());
        for (PaymentTransactionEntity tx : latestTransactions) {
            if (!existingIds.contains(tx.getId())) {
                tx.attachTo(this);
                this.transactions.add(tx);
            }
        }
    }

    void syncRefunds(List<RefundEntity> latestRefunds) {
        var byId = this.refunds.stream().collect(java.util.stream.Collectors.toMap(RefundEntity::getId, r -> r));
        for (RefundEntity candidate : latestRefunds) {
            RefundEntity existing = byId.get(candidate.getId());
            if (existing == null) {
                candidate.attachTo(this);
                this.refunds.add(candidate);
            } else {
                existing.updateFrom(candidate);
            }
        }
    }
}
