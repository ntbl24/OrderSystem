package com.abug.order.application.usecase;

import com.abug.order.application.port.in.ExpireOrderUseCase;
import com.abug.order.application.port.out.OrderRepository;
import com.abug.order.application.port.out.ProductStockPort;
import com.abug.order.domain.ReservationStatus;
import com.abug.order.domain.valueobject.OrderId;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

@Service
@RequiredArgsConstructor
public class OrderExpiryService implements ExpireOrderUseCase {
    private final OrderRepository orders;
    private final ProductStockPort inventory;
    private final Clock clock;

    @Override
    @Transactional
    public void expire(OrderId id) {
        var order = orders.lockById(id).orElseThrow();
        if (order.expire(clock.instant())) {
            if (order.getReservationStatus() == ReservationStatus.HELD) {
                InventorySettlement.settle(order, inventory, ReservationStatus.RELEASED);
            }
            orders.save(order);
        }
    }
}
