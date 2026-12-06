package com.abug.cart.application.port.in;

import com.abug.cart.domain.Cart;
import com.abug.cart.domain.CartId;
import com.abug.cart.domain.OrderId;

public interface InternalCartUseCase {
    Cart getSnapshot(CartId cartId);

    Cart lockForCheckout(CartId cartId);

    Cart unlockFromCheckout(CartId cartId);

    Cart completeCheckout(CartId cartId, OrderId orderId);
}

