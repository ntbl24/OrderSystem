package com.abug.order.application.usecase;

import com.abug.order.application.port.in.PaymentEventUseCase;
import com.abug.order.application.port.out.OrderRepository;
import com.abug.order.application.port.out.ProductStockPort;
import com.abug.order.domain.OrderStatus;
import com.abug.order.domain.model.OrderTransaction;
import com.abug.order.domain.ReservationStatus;
import com.abug.order.domain.TransactionType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

@Service
@RequiredArgsConstructor
public class PaymentEventService implements PaymentEventUseCase {
    private final OrderRepository orders;
    private final ProductStockPort inventory;
    private final Clock clock;

    @Override
    @Transactional
    public void paymentSucceeded(PaymentEvent event) {
        var order = orders.lockById(event.orderId()).orElseThrow();
        long amount = event.amount().longValueExact();
        OrderTransaction tx = OrderTransaction.create(
                event.paymentId().value(),
                TransactionType.CAPTURE,
                amount,
                event.currency(),
                event.paymentId().toString(),
                clock.instant()
        );
        if (order.recordTransaction(tx) && order.getStatus() == OrderStatus.PENDING) {
            order.confirm();
            if (order.getReservationStatus() == ReservationStatus.HELD) {
                InventorySettlement.settle(order, inventory, ReservationStatus.CONSUMED);
            }
        }
        orders.save(order);
    }

    @Override
    @Transactional
    public void paymentRefunded(PaymentEvent event) {
        var order = orders.lockById(event.orderId()).orElseThrow();
        long amount = event.amount().longValueExact();
        OrderTransaction tx = OrderTransaction.create(
                event.paymentId().value(),
                TransactionType.REFUND,
                amount,
                event.currency(),
                "refund:" + event.paymentId(),
                clock.instant()
        );
        if (order.recordTransaction(tx) && order.getReservationStatus() == ReservationStatus.CONSUMED) {
            InventorySettlement.settle(order, inventory, ReservationStatus.RETURNED);
        }
        orders.save(order);
    }
}
