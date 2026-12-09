package com.abug.order.application.port.in;

import com.abug.order.domain.model.Order;
import com.abug.order.domain.OrderStatus;
import com.abug.order.domain.valueobject.UserId;
import com.abug.order.domain.valueobject.OrderId;
import com.abug.order.domain.valueobject.OrderNumber;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface OrderQueryUseCase {
    Order getOrderById(OrderId id);

    Order getOrderByOrderNumber(OrderNumber number);

    List<Order> getMyOrders();

    List<Order> getOrdersByUserId(UserId userId);

    Page<Order> listForAdmin(OrderStatus status, Pageable pageable);

    Order getForAdmin(OrderId id);
}
