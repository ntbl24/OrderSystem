package com.abug.cart.infrastructure.persistence;

import com.abug.cart.domain.model.CartAddress;
import com.abug.cart.domain.model.CartItem;
import com.abug.cart.domain.valueobject.CartItemId;
import com.abug.cart.domain.valueobject.ProductId;
import com.abug.cart.domain.valueobject.VariantId;

final class CartItemMapper {
    private CartItemMapper() {}

    static CartItem toDomain(CartItemEntity entity) {
        return new CartItem(
                CartItemId.of(entity.getId()),
                ProductId.of(entity.getProductId()),
                VariantId.of(entity.getVariantId()),
                entity.getTitle(),
                entity.getSku(),
                entity.getThumbnail(),
                entity.getVariantOptions(),
                entity.getUnitPrice(),
                entity.getQuantity()
        );
    }

    static CartItemEntity toEntity(CartItem item) {
        return new CartItemEntity(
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

    static CartAddress toDomainAddress(CartAddressEntity entity) {
        return new CartAddress(
                entity.getId(),
                entity.getRecipientName(),
                entity.getPhone(),
                entity.getAddressLine(),
                entity.getWard(),
                entity.getDistrict(),
                entity.getProvince(),
                entity.getCountryCode(),
                entity.getAddressType()
        );
    }

    static CartAddressEntity toAddressEntity(CartAddress address) {
        return new CartAddressEntity(
                address.id(),
                address.recipientName(),
                address.phone(),
                address.addressLine(),
                address.ward(),
                address.district(),
                address.province(),
                address.countryCode(),
                address.addressType()
        );
    }
}
