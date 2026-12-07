package com.abug.payment.infrastructure.web.dto;

import com.abug.payment.domain.model.Refund;
import com.abug.payment.domain.RefundStatus;

import java.time.Instant;
import java.util.UUID;

public record RefundResponse(
        UUID id,
        UUID transactionId,
        long amount,
        String reason,
        RefundStatus status,
        String providerRefundId,
        Instant createdAt
) {
    public static RefundResponse from(Refund refund) {
        return new RefundResponse(
                refund.getId(),
                refund.getTransactionId(),
                refund.getAmount(),
                refund.getReason(),
                refund.getStatus(),
                refund.getProviderRefundId(),
                refund.getCreatedAt()
        );
    }
}

