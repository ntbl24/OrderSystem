package com.abug.payment.infrastructure.web.dto;

import com.abug.payment.domain.model.PaymentTransaction;
import com.abug.payment.domain.TransactionStatus;
import com.abug.payment.domain.TransactionType;

import java.time.Instant;
import java.util.UUID;

public record PaymentTransactionResponse(
        UUID id,
        UUID attemptId,
        TransactionType transactionType,
        long amount,
        String providerTransactionId,
        TransactionStatus status,
        Instant createdAt
) {
    public static PaymentTransactionResponse from(PaymentTransaction tx) {
        return new PaymentTransactionResponse(
                tx.id(),
                tx.attemptId(),
                tx.transactionType(),
                tx.amount(),
                tx.providerTransactionId(),
                tx.status(),
                tx.createdAt()
        );
    }
}

