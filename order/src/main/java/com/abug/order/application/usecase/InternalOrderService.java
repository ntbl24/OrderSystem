package com.abug.order.application.usecase;

import com.abug.order.application.port.in.InternalOrderUseCase;
import com.abug.order.application.port.out.OrderRepository;
import com.abug.order.common.exception.AppException;
import com.abug.order.common.exception.ErrorCode;
import com.abug.order.domain.model.Order;
import com.abug.order.domain.model.OrderTransaction;
import com.abug.order.domain.valueobject.OrderId;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

@Service
@RequiredArgsConstructor
@Transactional
public class InternalOrderService implements InternalOrderUseCase {
    private final OrderRepository orders;
    private final Clock clock;

    @Override
    public Order confirmOrder(OrderId id) {
        Order order = orders.lockById(id).orElseThrow(() -> new AppException(ErrorCode.ORDER_NOT_FOUND));
        order.confirm();
        return orders.save(order);
    }

    @Override
    public Order cancelOrderBySaga(OrderId id, String reason) {
        Order order = orders.lockById(id).orElseThrow(() -> new AppException(ErrorCode.ORDER_NOT_FOUND));
        order.cancel(reason, clock.instant());
        return orders.save(order);
    }

    @Override
    public Order expireOrder(OrderId id) {
        Order order = orders.lockById(id).orElseThrow(() -> new AppException(ErrorCode.ORDER_NOT_FOUND));
        if (order.expire(clock.instant())) {
            return orders.save(order);
        }
        return order;
    }

    @Override
    public Order recordTransaction(OrderId id, RecordTransactionCommand command) {
        Order order = orders.lockById(id).orElseThrow(() -> new AppException(ErrorCode.ORDER_NOT_FOUND));
        OrderTransaction tx = OrderTransaction.create(
                command.paymentId(),
                command.transactionType(),
                command.amount(),
                command.currencyCode(),
                command.referenceId(),
                clock.instant()
        );
        if (order.recordTransaction(tx)) {
            return orders.save(order);
        }
        return order;
    }
}

