package com.abug.order.application.port.out;

import com.abug.order.domain.model.Order;
import com.abug.order.domain.OrderStatus;
import com.abug.order.domain.valueobject.UserId;
import com.abug.order.domain.valueobject.CartId;
import com.abug.order.domain.valueobject.OrderId;
import com.abug.order.domain.valueobject.OrderNumber;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface OrderRepository {
    Optional<Order> findById(OrderId id);

    Optional<Order> lockById(OrderId id);

    Optional<Order> findByOrderNumber(OrderNumber orderNumber);

    Optional<Order> findByCartId(CartId cartId);

    Optional<Order> findByIdempotencyKey(String idempotencyKey);

    List<Order> findByUserId(UserId userId);

    Page<Order> findAll(OrderStatus status, Pageable pageable);

    List<OrderId> expiredIds(Instant now);

    Order save(Order order);
}
