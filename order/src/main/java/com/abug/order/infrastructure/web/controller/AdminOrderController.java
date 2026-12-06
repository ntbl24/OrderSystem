package com.abug.order.infrastructure.web.controller;

import com.abug.order.application.port.in.OrderQueryUseCase;
import com.abug.order.common.response.ApiResponse;
import com.abug.order.domain.OrderStatus;
import com.abug.order.domain.valueobject.OrderId;
import com.abug.order.infrastructure.web.dto.OrderResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/admin/orders")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminOrderController {
    private final OrderQueryUseCase orderQueryUseCase;

    @GetMapping
    public ApiResponse<Page<OrderResponse>> list(
            @RequestParam(required = false) OrderStatus status,
            Pageable pageable
    ) {
        return ApiResponse.success(orderQueryUseCase.listForAdmin(status, pageable).map(OrderResponse::from));
    }

    @GetMapping("/{id}")
    public ApiResponse<OrderResponse> detail(@PathVariable UUID id) {
        return ApiResponse.success(OrderResponse.from(orderQueryUseCase.getForAdmin(OrderId.of(id))));
    }
}

