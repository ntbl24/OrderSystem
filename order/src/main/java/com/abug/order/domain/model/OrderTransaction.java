package com.abug.order.domain.model;

import com.abug.order.common.exception.AppException;
import com.abug.order.common.exception.ErrorCode;
import com.abug.order.domain.TransactionType;

import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

public record OrderTransaction(
        UUID id,
        UUID paymentId,
        TransactionType transactionType,
        long amount,
        String currencyCode,
        String referenceId,
        Instant createdAt
) {
    public OrderTransaction {
        Objects.requireNonNull(id, "Transaction id cannot be null");
        Objects.requireNonNull(paymentId, "Payment id cannot be null");
        Objects.requireNonNull(transactionType, "Transaction type cannot be null");
        if (amount <= 0) {
            throw new AppException(ErrorCode.INVALID_INPUT, "Transaction amount must be positive");
        }
        if (currencyCode == null || currencyCode.trim().length() != 3) {
            throw new AppException(ErrorCode.INVALID_INPUT, "Currency code must be 3-letter ISO code");
        }
        currencyCode = currencyCode.trim().toUpperCase(Locale.ROOT);
        if (referenceId == null || referenceId.isBlank()) {
            throw new AppException(ErrorCode.INVALID_INPUT, "Reference id is required");
        }
        referenceId = referenceId.trim();
        createdAt = createdAt == null ? Instant.now() : createdAt;
    }

    public static OrderTransaction create(
            UUID paymentId,
            TransactionType transactionType,
            long amount,
            String currencyCode,
            String referenceId,
            Instant now
    ) {
        return new OrderTransaction(
                UUID.randomUUID(),
                paymentId,
                transactionType,
                amount,
                currencyCode,
                referenceId,
                now
        );
    }
}

