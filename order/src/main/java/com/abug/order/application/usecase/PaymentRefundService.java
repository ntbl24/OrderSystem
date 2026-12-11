package com.abug.order.application.usecase;

import com.abug.order.application.port.in.PaymentEventUseCase.PaymentEvent;
import com.abug.order.application.port.out.OrderRepository;
import com.abug.order.domain.TransactionType;
import com.abug.order.domain.model.OrderTransaction;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

@Service
@RequiredArgsConstructor
public class PaymentRefundService {
    private final OrderRepository orders;
    private final Clock clock;

    @Transactional
    public void recordRefund(PaymentEvent event) {
        var order = orders.lockById(event.orderId()).orElseThrow();
        long amount = event.amount().longValueExact();
        OrderTransaction tx = OrderTransaction.create(
                event.paymentId().value(), TransactionType.REFUND, amount, event.currency(),
                event.transactionId(), clock.instant());
        if (!event.paymentId().equals(order.getPaymentId())) {
            throw new IllegalArgumentException("Payment association mismatch");
        }
        if (order.recordTransaction(tx)) {
            if (order.refundedAmount() > order.capturedAmount()) {
                throw new IllegalArgumentException("Refund amount exceeds captured amount");
            }
            orders.save(order);
        }
    }
}
