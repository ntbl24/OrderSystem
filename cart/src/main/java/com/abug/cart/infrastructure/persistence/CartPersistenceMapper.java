package com.abug.cart.infrastructure.persistence;

import com.abug.cart.domain.model.Cart;
import com.abug.cart.domain.valueobject.CartId;
import com.abug.cart.domain.valueobject.OrderId;
import com.abug.cart.domain.valueobject.UserId;

public final class CartPersistenceMapper {
    private CartPersistenceMapper() {}

    public static Cart domain(CartEntity entity) {
        Cart cart = Cart.restore(
                new CartId(entity.getId()),
                entity.getUserId() == null ? null : UserId.of(entity.getUserId()),
                entity.getEmail(),
                entity.getCurrencyCode(),
                entity.getStatus(),
                entity.getDiscountTotal(),
                entity.getShippingTotal(),
                entity.getTaxTotal(),
                entity.getOrderId() == null ? null : OrderId.of(entity.getOrderId()),
                entity.getExpiresAt(),
                entity.getRowVersion(),
                entity.getItems().stream().map(CartItemMapper::toDomain).toList(),
                entity.getAddresses().stream().map(CartItemMapper::toDomainAddress).toList()
        );
        cart.restoreCheckoutOwner(entity.getCheckoutOwnerId());
        return cart;
    }

    public static void copy(Cart cart, CartEntity entity) {
        entity.checkoutOwner(cart.getCheckoutOwnerId());
        entity.update(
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
                cart.getExpiresAt()
        );
        entity.replaceItems(cart.getItems().stream().map(CartItemMapper::toEntity).toList());
        entity.replaceAddresses(cart.getAddresses().stream().map(CartItemMapper::toAddressEntity).toList());
    }
}
