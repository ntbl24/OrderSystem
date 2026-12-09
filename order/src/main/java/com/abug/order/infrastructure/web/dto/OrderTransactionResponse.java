package com.abug.order.infrastructure.web.dto;

import com.abug.order.domain.model.OrderTransaction;
import com.abug.order.domain.TransactionType;

import java.time.Instant;
import java.util.UUID;

public record OrderTransactionResponse(
        UUID id,
        UUID paymentId,
        TransactionType transactionType,
        long amount,
        String currencyCode,
        String referenceId,
        Instant createdAt
) {
    public static OrderTransactionResponse from(OrderTransaction tx) {
        return new OrderTransactionResponse(
                tx.id(),
                tx.paymentId(),
                tx.transactionType(),
                tx.amount(),
                tx.currencyCode(),
                tx.referenceId(),
                tx.createdAt()
        );
    }
}

