package com.abug.payment.application.port.in;

import com.abug.payment.domain.OrderId;
import com.abug.payment.domain.Payment;
import com.abug.payment.domain.PaymentId;
import com.abug.payment.domain.UserId;

import java.util.UUID;

public interface PaymentUseCase {
    Payment getForBuyer(PaymentId id);

    Payment createPaymentAndInitiate(CreatePaymentCommand command);

    Payment authorize(PaymentId id, String idempotencyKey);

    Payment capture(PaymentId id, long amount, String idempotencyKey);

    Payment cancel(PaymentId id, String idempotencyKey);

    Payment refund(PaymentId id, long amount, String reason, String actor, String idempotencyKey);

    Payment recheck(PaymentId id);

    record CreatePaymentCommand(
            OrderId orderId,
            UserId userId,
            long amount,
            String currencyCode,
            String provider,
            String idempotencyKey,
            String clientIp,
            UUID attemptId
    ) {}
}

