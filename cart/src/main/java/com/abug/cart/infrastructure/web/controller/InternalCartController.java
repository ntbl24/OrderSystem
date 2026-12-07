package com.abug.cart.infrastructure.web.controller;

import com.abug.cart.application.port.in.InternalCartUseCase;
import com.abug.cart.common.response.ApiResponse;
import com.abug.cart.domain.valueobject.CartId;
import com.abug.cart.domain.valueobject.OrderId;
import com.abug.cart.infrastructure.web.dto.CartResponse;
import com.abug.cart.infrastructure.web.dto.CompleteCartRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/internal/carts")
@PreAuthorize("hasAuthority('cart:internal')")
@RequiredArgsConstructor
public class InternalCartController {
    private final InternalCartUseCase internalCartUseCase;

    @GetMapping("/{id}")
    public ApiResponse<CartResponse> getSnapshot(@PathVariable UUID id) {
        return ApiResponse.success(CartResponse.from(internalCartUseCase.getSnapshot(new CartId(id))));
    }

    @PostMapping("/{id}/lock")
    public ApiResponse<CartResponse> lockForCheckout(@PathVariable UUID id) {
        return ApiResponse.success(CartResponse.from(internalCartUseCase.lockForCheckout(new CartId(id))));
    }

    @PostMapping("/{id}/unlock")
    public ApiResponse<CartResponse> unlockFromCheckout(@PathVariable UUID id) {
        return ApiResponse.success(CartResponse.from(internalCartUseCase.unlockFromCheckout(new CartId(id))));
    }

    @PostMapping("/{id}/complete")
    public ApiResponse<CartResponse> completeCheckout(
            @PathVariable UUID id,
            @Valid @RequestBody CompleteCartRequest request
    ) {
        return ApiResponse.success(CartResponse.from(
                internalCartUseCase.completeCheckout(new CartId(id), OrderId.of(request.orderId()))));
    }
}

