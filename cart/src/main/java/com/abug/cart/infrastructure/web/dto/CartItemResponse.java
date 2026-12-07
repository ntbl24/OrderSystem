package com.abug.cart.infrastructure.web.dto;

import com.abug.cart.domain.model.CartItem;

import java.util.Map;
import java.util.UUID;

public record CartItemResponse(
        UUID id,
        UUID productId,
        UUID variantId,
        String title,
        String sku,
        String thumbnail,
        Map<String, String> variantOptions,
        long unitPrice,
        int quantity,
        long subtotal
) {
    public static CartItemResponse from(CartItem item) {
        return new CartItemResponse(
                item.getId().value(),
                item.getProductId().value(),
                item.getVariantId().value(),
                item.getTitle(),
                item.getSku(),
                item.getThumbnail(),
                item.getVariantOptions(),
                item.getUnitPrice(),
                item.getQuantity(),
                item.getSubtotal()
        );
    }
}
