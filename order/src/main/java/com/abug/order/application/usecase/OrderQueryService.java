package com.abug.order.application.usecase;

import com.abug.order.application.port.in.OrderQueryUseCase;
import com.abug.order.application.port.out.OrderRepository;
import com.abug.order.common.exception.AppException;
import com.abug.order.common.exception.ErrorCode;
import com.abug.order.domain.model.Order;
import com.abug.order.domain.OrderStatus;
import com.abug.order.domain.valueobject.UserId;
import com.abug.order.domain.valueobject.OrderId;
import com.abug.order.domain.valueobject.OrderNumber;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OrderQueryService implements OrderQueryUseCase {
    private final OrderRepository orders;
    private final OrderAccessService access;

    @Override
    public Order getOrderById(OrderId id) {
        return access.owned(orders.findById(id).orElseThrow(() -> new AppException(ErrorCode.ORDER_NOT_FOUND)));
    }

    @Override
    public Order getOrderByOrderNumber(OrderNumber number) {
        return access.owned(orders.findByOrderNumber(number).orElseThrow(() -> new AppException(ErrorCode.ORDER_NOT_FOUND)));
    }

    @Override
    public List<Order> getMyOrders() {
        return orders.findByUserId(access.currentBuyerId());
    }

    @Override
    public List<Order> getOrdersByUserId(UserId userId) {
        access.owner(userId);
        return orders.findByUserId(userId);
    }

    @Override
    public Page<Order> listForAdmin(OrderStatus status, Pageable pageable) {
        return orders.findAll(status, pageable);
    }

    @Override
    public Order getForAdmin(OrderId id) {
        return orders.findById(id).orElseThrow(() -> new AppException(ErrorCode.ORDER_NOT_FOUND));
    }
}
