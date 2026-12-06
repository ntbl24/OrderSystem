package com.abug.cart.application.port.out;

import com.abug.cart.domain.Cart;
import com.abug.cart.domain.CartId;
import com.abug.cart.domain.UserId;

import java.util.Optional;

public interface CartRepository {
    Optional<Cart> findById(CartId id);

    Optional<Cart> lockById(CartId id);

    Optional<Cart> findActiveByUserId(UserId userId);

    Cart save(Cart cart);

    void deleteById(CartId id);
}
