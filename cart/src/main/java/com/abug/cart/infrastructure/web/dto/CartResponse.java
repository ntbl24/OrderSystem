package com.abug.cart.infrastructure.web.dto;

import com.abug.cart.domain.model.Cart;
import com.abug.cart.domain.CartStatus;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record CartResponse(
        UUID id,
        UUID userId,
        String email,
        String currencyCode,
        CartStatus status,
        long subtotal,
        long discountTotal,
        long shippingTotal,
        long taxTotal,
        long total,
        UUID orderId,
        Instant expiresAt,
        Long rowVersion,
        List<CartItemResponse> items,
        List<CartAddressResponse> addresses,
        UUID checkoutOwnerId
) {
    public static CartResponse from(Cart cart) {
        return new CartResponse(
                cart.getId().value(),
                cart.getUserId() == null ? null : cart.getUserId().value(),
                cart.getEmail(),
                cart.getCurrencyCode(),
                cart.getStatus(),
                cart.getSubtotal(),
                cart.getDiscountTotal(),
                cart.getShippingTotal(),
                cart.getTaxTotal(),
                cart.getTotal(),
                cart.getOrderId() == null ? null : cart.getOrderId().value(),
                cart.getExpiresAt(),
                cart.getRowVersion(),
                cart.getItems().stream().map(CartItemResponse::from).toList(),
                cart.getAddresses().stream().map(CartAddressResponse::from).toList(),
                cart.getCheckoutOwnerId()
        );
    }
}
