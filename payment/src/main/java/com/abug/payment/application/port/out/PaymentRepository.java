package com.abug.payment.application.port.out;

import com.abug.payment.domain.OrderId;
import com.abug.payment.domain.Payment;
import com.abug.payment.domain.PaymentId;

import java.util.Optional;

public interface PaymentRepository {
    Optional<Payment> findById(PaymentId id);

    Optional<Payment> lockById(PaymentId id);

    Optional<Payment> findByOrderId(OrderId orderId);

    Optional<Payment> findByAttemptIdempotencyKey(String idempotencyKey);

    Optional<Payment> lockByAttemptProviderReference(String providerReference);

    Payment save(Payment payment);
}
