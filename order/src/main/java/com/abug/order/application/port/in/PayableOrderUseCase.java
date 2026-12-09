package com.abug.order.application.port.in;

import java.math.BigDecimal;
import java.time.Instant;

import com.abug.order.domain.valueobject.OrderId;
import com.abug.order.domain.valueobject.UserId;

public interface PayableOrderUseCase {
    PayableOrder lockForPayment(OrderId id, UserId buyerId);
    void lockForCallback(OrderId id);

    record PayableOrder(OrderId id, UserId buyerId, BigDecimal amount, String currency, Instant expiresAt) {
    }
}
