package com.abug.order.application.port.in;

import com.abug.order.domain.model.Order;
import com.abug.order.domain.valueobject.OrderId;

public interface UpdateOrderUseCase {
    Order cancelOrder(OrderId id, String reason);
}
