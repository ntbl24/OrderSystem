package com.abug.order.infrastructure.web.controller;

import com.abug.order.application.port.in.InternalOrderUseCase;
import com.abug.order.application.port.in.PlaceOrderUseCase;
import com.abug.order.common.response.ApiResponse;
import com.abug.order.domain.valueobject.OrderId;
import com.abug.order.infrastructure.web.dto.CancelOrderRequest;
import com.abug.order.infrastructure.web.dto.CreateOrderFromSnapshotRequest;
import com.abug.order.infrastructure.web.dto.OrderResponse;
import com.abug.order.infrastructure.web.dto.RecordTransactionRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/internal/orders")
@PreAuthorize("hasAuthority('order:internal')")
@RequiredArgsConstructor
public class InternalOrderController {
    private final PlaceOrderUseCase placeOrderUseCase;
    private final InternalOrderUseCase internalOrderUseCase;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<OrderResponse> createFromSnapshot(@Valid @RequestBody CreateOrderFromSnapshotRequest request) {
        return ApiResponse.success(OrderResponse.from(placeOrderUseCase.placeFromSnapshot(request.toCommand())));
    }

    @PostMapping("/{id}/confirm")
    public ApiResponse<OrderResponse> confirm(@PathVariable UUID id) {
        return ApiResponse.success(OrderResponse.from(internalOrderUseCase.confirmOrder(OrderId.of(id))));
    }

    @PostMapping("/{id}/cancel")
    public ApiResponse<OrderResponse> cancel(
            @PathVariable UUID id,
            @RequestBody(required = false) CancelOrderRequest request
    ) {
        String reason = request == null ? null : request.reason();
        return ApiResponse.success(OrderResponse.from(internalOrderUseCase.cancelOrderBySaga(OrderId.of(id), reason)));
    }

    @PostMapping("/{id}/expire")
    public ApiResponse<OrderResponse> expire(@PathVariable UUID id) {
        return ApiResponse.success(OrderResponse.from(internalOrderUseCase.expireOrder(OrderId.of(id))));
    }

    @PostMapping("/{id}/transactions")
    public ApiResponse<OrderResponse> recordTransaction(
            @PathVariable UUID id,
            @Valid @RequestBody RecordTransactionRequest request
    ) {
        return ApiResponse.success(OrderResponse.from(
                internalOrderUseCase.recordTransaction(OrderId.of(id), request.toCommand())));
    }
}

