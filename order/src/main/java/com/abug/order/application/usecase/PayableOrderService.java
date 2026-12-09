package com.abug.order.application.usecase;

import com.abug.order.application.port.in.PayableOrderUseCase;
import com.abug.order.application.port.out.OrderRepository;
import com.abug.order.common.exception.AppException;
import com.abug.order.common.exception.ErrorCode;
import com.abug.order.domain.OrderStatus;
import com.abug.order.domain.valueobject.UserId;
import com.abug.order.domain.valueobject.OrderId;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;

@Service
@RequiredArgsConstructor
public class PayableOrderService implements PayableOrderUseCase {
    private final OrderRepository orders;
    private final Clock clock;

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public PayableOrder lockForPayment(OrderId id, UserId buyerId) {
        var order = orders.lockById(id).orElseThrow(() -> new AppException(ErrorCode.ORDER_NOT_FOUND));
        if (order.getUserId() == null || !order.getUserId().equals(buyerId)) {
            throw new AppException(ErrorCode.ORDER_NOT_FOUND);
        }
        if (order.expire(clock.instant()) || order.getStatus() != OrderStatus.PENDING) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Order is not payable");
        }
        return new PayableOrder(
                order.getId(),
                order.getUserId(),
                BigDecimal.valueOf(order.getTotal()),
                order.getCurrencyCode(),
                order.getExpiresAt()
        );
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void lockForCallback(OrderId id) {
        orders.lockById(id).orElseThrow(() -> new AppException(ErrorCode.ORDER_NOT_FOUND));
    }
}
