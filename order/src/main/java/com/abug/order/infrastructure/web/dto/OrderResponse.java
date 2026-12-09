package com.abug.order.infrastructure.web.dto;

import com.abug.order.domain.model.Order;
import com.abug.order.domain.OrderStatus;
import com.abug.order.domain.PaymentStatus;
import com.abug.order.domain.ReservationStatus;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record OrderResponse(
        UUID id,
        String orderNumber,
        UUID userId,
        UUID cartId,
        OrderStatus status,
        PaymentStatus paymentStatus,
        ReservationStatus reservationStatus,
        String currencyCode,
        long subtotal,
        long discountTotal,
        long shippingTotal,
        long taxTotal,
        long total,
        long capturedAmount,
        long refundedAmount,
        OrderAddressResponse shippingAddress,
        String paymentMethod,
        String notes,
        Instant expiresAt,
        Instant placedAt,
        Instant canceledAt,
        String cancelReason,
        Long rowVersion,
        List<OrderItemResponse> items,
        List<OrderTransactionResponse> transactions
) {
    public static OrderResponse from(Order order) {
        return new OrderResponse(
                order.getId().value(),
                order.getOrderNumber().value(),
                order.getUserId() == null ? null : order.getUserId().value(),
                order.getCartId().value(),
                order.getStatus(),
                order.getPaymentStatus(),
                order.getReservationStatus(),
                order.getCurrencyCode(),
                order.getSubtotal(),
                order.getDiscountTotal(),
                order.getShippingTotal(),
                order.getTaxTotal(),
                order.getTotal(),
                order.capturedAmount(),
                order.refundedAmount(),
                OrderAddressResponse.from(order.getShippingAddress()),
                order.getPaymentMethod(),
                order.getNotes(),
                order.getExpiresAt(),
                order.getPlacedAt(),
                order.getCanceledAt(),
                order.getCancelReason(),
                order.getRowVersion(),
                order.getItems().stream().map(OrderItemResponse::from).toList(),
                order.getTransactions().stream().map(OrderTransactionResponse::from).toList()
        );
    }
}
