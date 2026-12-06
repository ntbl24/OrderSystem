package com.abug.order.infrastructure.web.controller;

import com.abug.order.application.port.in.OrderQueryUseCase;
import com.abug.order.application.port.in.UpdateOrderUseCase;
import com.abug.order.common.response.ApiResponse;
import com.abug.order.domain.valueobject.OrderId;
import com.abug.order.domain.valueobject.OrderNumber;
import com.abug.order.infrastructure.web.dto.CancelOrderRequest;
import com.abug.order.infrastructure.web.dto.OrderResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/orders")
@RequiredArgsConstructor
public class OrderController {
    private final OrderQueryUseCase orderQueryUseCase;
    private final UpdateOrderUseCase updateOrderUseCase;

    @GetMapping
    public ApiResponse<List<OrderResponse>> myOrders() {
        return ApiResponse.success(orderQueryUseCase.getMyOrders().stream().map(OrderResponse::from).toList());
    }

    @GetMapping("/{id}")
    public ApiResponse<OrderResponse> get(@PathVariable UUID id) {
        return ApiResponse.success(OrderResponse.from(orderQueryUseCase.getOrderById(OrderId.of(id))));
    }

    @GetMapping("/number/{number}")
    public ApiResponse<OrderResponse> byNumber(@PathVariable String number) {
        return ApiResponse.success(OrderResponse.from(orderQueryUseCase.getOrderByOrderNumber(OrderNumber.of(number))));
    }

    @PostMapping("/{id}/cancel")
    public ApiResponse<OrderResponse> cancel(
            @PathVariable UUID id,
            @RequestBody(required = false) CancelOrderRequest request
    ) {
        String reason = request == null ? null : request.reason();
        return ApiResponse.success(OrderResponse.from(updateOrderUseCase.cancelOrder(OrderId.of(id), reason)));
    }
}
