package com.abug.order.application.usecase;

import com.abug.order.application.port.in.PaymentEventUseCase.PaymentEvent;
import com.abug.order.application.port.out.OrderRepository;
import com.abug.order.application.port.out.ProductStockPort;
import com.abug.order.domain.OrderStatus;
import com.abug.order.domain.PaymentStatus;
import com.abug.order.domain.ReservationStatus;
import com.abug.order.domain.TransactionType;
import com.abug.order.domain.model.OrderTransaction;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

@Service
@RequiredArgsConstructor
public class PaymentCaptureService {
    private final OrderRepository orders;
    private final ProductStockPort inventory;
    private final Clock clock;

    @Transactional
    public void capture(PaymentEvent event) {
        var order = orders.lockById(event.orderId()).orElseThrow();
        if (order.getPaymentId() != null && !order.getPaymentId().equals(event.paymentId())) {
            throw new IllegalArgumentException("Payment association mismatch");
        }
        long amount = event.amount().longValueExact();
        OrderTransaction tx = OrderTransaction.create(
                event.paymentId().value(), TransactionType.CAPTURE, amount, event.currency(),
                event.transactionId(), clock.instant());
        if (order.recordTransaction(tx)) {
            if (order.capturedAmount() > order.getTotal()) {
                throw new IllegalArgumentException("Captured amount exceeds order total");
            }
            if (order.capturedAmount() == order.getTotal() && order.getTotal() > 0
                    && order.getStatus() == OrderStatus.PENDING) {
                order.confirm();
                if (order.getReservationStatus() == ReservationStatus.HELD) {
                    InventorySettlement.settle(order, inventory, ReservationStatus.CONSUMED);
                }
            } else if (order.getStatus() != OrderStatus.PENDING
                    && order.getPaymentStatus() != PaymentStatus.PAID) {
                throw new IllegalStateException("Late payment requires review");
            }
            orders.save(order);
        }
    }
}
