package com.abug.cart.infrastructure.web.dto;

public record CheckoutLockResponse(
        boolean accepted,
        String code,
        CartResponse cart
) {
}
