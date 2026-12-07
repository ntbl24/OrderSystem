package com.abug.payment.application.port.out;

import com.abug.payment.domain.valueobject.OrderId;
import com.abug.payment.domain.model.Payment;
import com.abug.payment.domain.valueobject.PaymentId;

import java.util.Optional;

public interface PaymentRepository {
    Optional<Payment> findById(PaymentId id);

    Optional<Payment> lockById(PaymentId id);

    Optional<Payment> findByOrderId(OrderId orderId);

    Optional<Payment> findByAttemptIdempotencyKey(String idempotencyKey);

    Optional<Payment> lockByAttemptProviderReference(String providerReference);

    Payment save(Payment payment);
}
