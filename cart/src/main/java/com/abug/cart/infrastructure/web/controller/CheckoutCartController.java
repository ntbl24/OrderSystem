package com.abug.cart.infrastructure.web.controller;

import com.abug.cart.application.usecase.CheckoutCartService;
import com.abug.cart.common.response.ApiResponse;
import com.abug.cart.infrastructure.web.dto.CartResponse;
import com.abug.cart.infrastructure.web.dto.CheckoutLockRequest;
import com.abug.cart.infrastructure.web.dto.CheckoutLockResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/internal/carts")
@PreAuthorize("hasAuthority('cart:internal')")
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.checkout.enabled", havingValue = "true")
public class CheckoutCartController {
    private final CheckoutCartService checkout;

    @PostMapping("/{id}/checkout-lock")
    public ApiResponse<CheckoutLockResponse> lock(
            @PathVariable UUID id,
            @Valid @RequestBody CheckoutLockRequest request
    ) {
        var result = checkout.lock(
                id,
                request.checkoutId(),
                request.buyerId(),
                request.expectedVersion(),
                request.expectedTotal(),
                request.currencyCode()
        );
        return ApiResponse.success(new CheckoutLockResponse(
                result.accepted(),
                result.code(),
                CartResponse.from(result.cart())
        ));
    }
}
