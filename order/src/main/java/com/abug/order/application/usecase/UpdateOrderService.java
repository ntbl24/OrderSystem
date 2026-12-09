package com.abug.order.application.usecase;

import com.abug.order.application.port.in.CheckoutCancellationUseCase;
import com.abug.order.application.port.in.UpdateOrderUseCase;
import com.abug.order.application.port.out.OrderRepository;
import com.abug.order.application.port.out.ProductStockPort;
import com.abug.order.common.exception.AppException;
import com.abug.order.common.exception.ErrorCode;
import com.abug.order.domain.ReservationStatus;
import com.abug.order.domain.model.Order;
import com.abug.order.domain.valueobject.OrderId;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

@Service
public class UpdateOrderService implements UpdateOrderUseCase {
    private final OrderRepository orders;
    private final ProductStockPort inventory;
    private final OrderAccessService access;
    private final Clock clock;
    private final ObjectProvider<CheckoutCancellationUseCase> checkout;

    public UpdateOrderService(
            OrderRepository orders,
            ProductStockPort inventory,
            OrderAccessService access,
            Clock clock
    ) {
        this(orders, inventory, access, clock, null);
    }

    @Autowired
    public UpdateOrderService(
            OrderRepository orders,
            ProductStockPort inventory,
            OrderAccessService access,
            Clock clock,
            ObjectProvider<CheckoutCancellationUseCase> checkout
    ) {
        this.orders = orders;
        this.inventory = inventory;
        this.access = access;
        this.clock = clock;
        this.checkout = checkout;
    }

    @Override
    @Transactional
    public Order cancelOrder(OrderId id, String reason) {
        CheckoutCancellationUseCase cancellation = checkout == null ? null : checkout.getIfAvailable();
        if (cancellation != null) {
            access.owned(orders.findById(id).orElseThrow(() -> new AppException(ErrorCode.ORDER_NOT_FOUND)));
            if (cancellation.requestCancel(id.value())) {
                return orders.findById(id).orElseThrow();
            }
        }
        Order order = access.owned(orders.lockById(id)
                .orElseThrow(() -> new AppException(ErrorCode.ORDER_NOT_FOUND)));
        order.cancel(reason, clock.instant());
        if (order.getReservationStatus() == ReservationStatus.HELD) {
            InventorySettlement.settle(order, inventory, ReservationStatus.RELEASED);
        }
        return orders.save(order);
    }
}
