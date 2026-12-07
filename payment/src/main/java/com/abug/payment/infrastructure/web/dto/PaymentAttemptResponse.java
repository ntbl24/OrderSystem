package com.abug.payment.infrastructure.web.dto;

import com.abug.payment.domain.AttemptStatus;
import com.abug.payment.domain.model.PaymentAttempt;

import java.time.Instant;
import java.util.UUID;

public record PaymentAttemptResponse(
        UUID id,
        String provider,
        String providerReference,
        AttemptStatus status,
        String checkoutUrl,
        Instant expiresAt,
        Instant createdAt
) {
    public static PaymentAttemptResponse from(PaymentAttempt attempt) {
        return new PaymentAttemptResponse(
                attempt.getId(),
                attempt.getProvider(),
                attempt.getProviderReference(),
                attempt.getStatus(),
                attempt.getCheckoutUrl(),
                attempt.getExpiresAt(),
                attempt.getCreatedAt()
        );
    }
}

