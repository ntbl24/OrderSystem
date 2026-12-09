package com.abug.order.application.usecase;

import com.abug.order.application.port.in.CheckoutCancellationUseCase;
import com.abug.order.application.port.in.ExpireOrderUseCase;
import com.abug.order.application.port.out.OrderRepository;
import com.abug.order.application.port.out.ProductStockPort;
import com.abug.order.domain.ReservationStatus;
import com.abug.order.domain.valueobject.OrderId;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

@Service
public class OrderExpiryService implements ExpireOrderUseCase {
    private final OrderRepository orders;
    private final ProductStockPort inventory;
    private final Clock clock;
    private final ObjectProvider<CheckoutCancellationUseCase> checkout;

    public OrderExpiryService(OrderRepository orders, ProductStockPort inventory, Clock clock) {
        this(orders, inventory, clock, null);
    }

    @Autowired
    public OrderExpiryService(
            OrderRepository orders,
            ProductStockPort inventory,
            Clock clock,
            ObjectProvider<CheckoutCancellationUseCase> checkout
    ) {
        this.orders = orders;
        this.inventory = inventory;
        this.clock = clock;
        this.checkout = checkout;
    }

    @Override
    @Transactional
    public void expire(OrderId id) {
        CheckoutCancellationUseCase cancellation = checkout == null ? null : checkout.getIfAvailable();
        if (cancellation != null) {
            var candidate = orders.findById(id).orElseThrow();
            if (candidate.getExpiresAt() != null
                    && !candidate.getExpiresAt().isAfter(clock.instant())
                    && cancellation.requestCancel(id.value())) {
                return;
            }
        }
        var order = orders.lockById(id).orElseThrow();
        if (order.expire(clock.instant())) {
            if (order.getReservationStatus() == ReservationStatus.HELD) {
                InventorySettlement.settle(order, inventory, ReservationStatus.RELEASED);
            }
            orders.save(order);
        }
    }
}
