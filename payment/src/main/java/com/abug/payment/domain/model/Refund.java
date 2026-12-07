package com.abug.payment.domain.model;

import com.abug.payment.common.exception.AppException;
import com.abug.payment.common.exception.ErrorCode;
import com.abug.payment.domain.RefundStatus;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public final class Refund {
    private final UUID id;
    private final UUID transactionId;
    private final long amount;
    private final String reason;
    private RefundStatus status;
    private String providerRefundId;
    private final String idempotencyKey;
    private final Instant createdAt;
    private Instant updatedAt;

    public Refund(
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
        this.id = Objects.requireNonNull(id, "Refund id cannot be null");
        this.transactionId = transactionId;
        if (amount <= 0) {
            throw new AppException(ErrorCode.INVALID_INPUT, "Refund amount must be positive");
        }
        this.amount = amount;
        this.reason = reason;
        this.status = Objects.requireNonNull(status, "Refund status is required");
        this.providerRefundId = providerRefundId;
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new AppException(ErrorCode.INVALID_INPUT, "Idempotency key is required");
        }
        this.idempotencyKey = idempotencyKey.trim();
        this.createdAt = createdAt == null ? Instant.now() : createdAt;
        this.updatedAt = updatedAt == null ? this.createdAt : updatedAt;
    }

    public static Refund create(
            UUID transactionId,
            long amount,
            String reason,
            String idempotencyKey,
            Instant now
    ) {
        return new Refund(
                UUID.randomUUID(),
                transactionId,
                amount,
                reason,
                RefundStatus.PENDING,
                null,
                idempotencyKey,
                now,
                now
        );
    }

    public void markSucceeded(String providerRefundId, Instant now) {
        this.status = RefundStatus.SUCCEEDED;
        this.providerRefundId = providerRefundId;
        this.updatedAt = now;
    }

    public void markFailed(Instant now) {
        if (this.status == RefundStatus.SUCCEEDED) {
            return;
        }
        this.status = RefundStatus.FAILED;
        this.updatedAt = now;
    }

    public UUID getId() { return id; }
    public UUID getTransactionId() { return transactionId; }
    public long getAmount() { return amount; }
    public String getReason() { return reason; }
    public RefundStatus getStatus() { return status; }
    public String getProviderRefundId() { return providerRefundId; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}

