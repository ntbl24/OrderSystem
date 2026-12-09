package com.abug.payment.application.port.out;

import com.abug.payment.domain.model.Payment;

import java.util.UUID;

/**
 * Outbound port isolating checkout-saga ownership and durable event emission
 * from payment application services.
 */
public interface CheckoutPaymentPort {
    boolean owns(Payment payment);

    void captures(Payment payment);

    void failed(Payment payment, UUID attemptId, String code);
}
