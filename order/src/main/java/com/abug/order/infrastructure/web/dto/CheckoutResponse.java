package com.abug.order.infrastructure.web.dto;

import com.abug.order.application.port.in.CheckoutUseCase;

import java.time.Instant;
import java.util.UUID;

public record CheckoutResponse(
        UUID checkoutId,
        UUID orderId,
        UUID paymentId,
        String state,
        String step,
        String checkoutUrl,
        Instant expiresAt,
        String error,
        String orderStatus,
        String paymentStatus
) {
    public static CheckoutResponse from(CheckoutUseCase.View view) {
        return new CheckoutResponse(
                view.checkoutId(),
                view.orderId(),
                view.paymentId(),
                view.state(),
                view.step(),
                view.checkoutUrl(),
                view.expiresAt(),
                view.error(),
                view.orderStatus(),
                view.paymentStatus()
        );
    }
}
