package com.abug.cart.application.port.in;

import com.abug.cart.domain.model.Cart;
import com.abug.cart.domain.valueobject.CartId;
import com.abug.cart.domain.valueobject.OrderId;

public interface InternalCartUseCase {
    Cart getSnapshot(CartId cartId);

    Cart lockForCheckout(CartId cartId);

    Cart unlockFromCheckout(CartId cartId);

    Cart completeCheckout(CartId cartId, OrderId orderId);
}

