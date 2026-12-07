package com.abug.payment.domain.model;

import com.abug.payment.common.exception.AppException;
import com.abug.payment.common.exception.ErrorCode;
import com.abug.payment.domain.TransactionStatus;
import com.abug.payment.domain.TransactionType;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record PaymentTransaction(
        UUID id,
        UUID attemptId,
        TransactionType transactionType,
        long amount,
        String providerTransactionId,
        TransactionStatus status,
        String idempotencyKey,
        Instant createdAt
) {
    public PaymentTransaction {
        Objects.requireNonNull(id, "Transaction id cannot be null");
        Objects.requireNonNull(transactionType, "Transaction type cannot be null");
        if (amount <= 0) {
            throw new AppException(ErrorCode.INVALID_INPUT, "Transaction amount must be positive");
        }
        Objects.requireNonNull(status, "Transaction status cannot be null");
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new AppException(ErrorCode.INVALID_INPUT, "Idempotency key is required");
        }
        idempotencyKey = idempotencyKey.trim();
        createdAt = createdAt == null ? Instant.now() : createdAt;
    }

    public static PaymentTransaction create(
            UUID attemptId,
            TransactionType transactionType,
            long amount,
            String providerTransactionId,
            TransactionStatus status,
            String idempotencyKey,
            Instant now
    ) {
        return new PaymentTransaction(
                UUID.randomUUID(),
                attemptId,
                transactionType,
                amount,
                providerTransactionId,
                status,
                idempotencyKey,
                now
        );
    }
}

