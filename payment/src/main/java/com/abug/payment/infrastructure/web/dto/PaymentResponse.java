package com.abug.payment.infrastructure.web.dto;

import com.abug.payment.domain.model.Payment;
import com.abug.payment.domain.PaymentStatus;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record PaymentResponse(
        UUID id,
        UUID orderId,
        UUID userId,
        long amount,
        String currencyCode,
        PaymentStatus status,
        long capturedAmount,
        long refundedAmount,
        Long rowVersion,
        Instant createdAt,
        Instant updatedAt,
        List<PaymentAttemptResponse> attempts,
        List<PaymentTransactionResponse> transactions,
        List<RefundResponse> refunds
) {
    public static PaymentResponse from(Payment payment) {
        return new PaymentResponse(
                payment.getId().value(),
                payment.getOrderId().value(),
                payment.getUserId() == null ? null : payment.getUserId().value(),
                payment.getAmount(),
                payment.getCurrencyCode(),
                payment.getStatus(),
                payment.getCapturedAmount(),
                payment.getRefundedAmount(),
                payment.getRowVersion(),
                payment.getCreatedAt(),
                payment.getUpdatedAt(),
                payment.getAttempts().stream().map(PaymentAttemptResponse::from).toList(),
                payment.getTransactions().stream().map(PaymentTransactionResponse::from).toList(),
                payment.getRefunds().stream().map(RefundResponse::from).toList()
        );
    }
}

