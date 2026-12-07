package com.abug.cart.application.port.out;

import com.abug.cart.domain.model.Cart;
import com.abug.cart.domain.valueobject.CartId;
import com.abug.cart.domain.valueobject.UserId;

import java.util.Optional;

public interface CartRepository {
    Optional<Cart> findById(CartId id);

    Optional<Cart> lockById(CartId id);

    Optional<Cart> findActiveByUserId(UserId userId);

    Cart save(Cart cart);

    void deleteById(CartId id);
}
