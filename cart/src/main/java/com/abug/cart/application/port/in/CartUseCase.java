package com.abug.cart.application.port.in;

import com.abug.cart.domain.AddressType;
import com.abug.cart.domain.Cart;
import com.abug.cart.domain.CartId;
import com.abug.cart.domain.CartItemId;
import com.abug.cart.domain.VariantId;

import java.util.List;

public interface CartUseCase {
    Cart createCart(CreateCartCommand command);

    Cart getCart(CartId cartId);

    Cart getActiveCart();

    Cart addItem(CartId cartId, AddCartItemCommand command);

    Cart updateItemQuantity(CartId cartId, CartItemId itemId, int quantity);

    Cart removeItem(CartId cartId, CartItemId itemId);

    Cart clearCart(CartId cartId);

    Cart setAddress(CartId cartId, SetCartAddressCommand command);

    void deleteCart(CartId cartId);

    record CreateCartCommand(String currencyCode, List<AddCartItemCommand> items) {}

    record AddCartItemCommand(VariantId variantId, int quantity) {}

    record SetCartAddressCommand(
            String recipientName,
            String phone,
            String addressLine,
            String ward,
            String district,
            String province,
            String countryCode,
            AddressType addressType
    ) {}
}

