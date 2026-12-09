package com.abug.order.infrastructure.web.dto;

import com.abug.order.domain.model.OrderItem;

import java.util.Map;
import java.util.UUID;

public record OrderItemResponse(
        UUID id,
        UUID productId,
        UUID variantId,
        String productName,
        String sku,
        String thumbnail,
        Map<String, String> variantOptions,
        long unitPrice,
        int quantity,
        long subtotal
) {
    public static OrderItemResponse from(OrderItem item) {
        return new OrderItemResponse(
                item.getId(),
                item.getProductId().value(),
                item.getVariantId().value(),
                item.getProductName(),
                item.getSku(),
                item.getThumbnail(),
                item.getVariantOptions(),
                item.getUnitPrice(),
                item.getQuantity(),
                item.getSubtotal()
        );
    }
}
