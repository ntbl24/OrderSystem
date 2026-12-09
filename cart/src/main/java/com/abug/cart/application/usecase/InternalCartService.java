package com.abug.cart.application.usecase;

import com.abug.cart.application.port.in.InternalCartUseCase;
import com.abug.cart.application.port.out.CartRepository;
import com.abug.cart.common.exception.AppException;
import com.abug.cart.common.exception.ErrorCode;
import com.abug.cart.domain.model.Cart;
import com.abug.cart.domain.valueobject.CartId;
import com.abug.cart.domain.valueobject.OrderId;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

@Service
@RequiredArgsConstructor
@Transactional
public class InternalCartService implements InternalCartUseCase {
    private final CartRepository carts;
    private final CartPricingService pricing;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public Cart getSnapshot(CartId cartId) {
        return carts.findById(cartId)
                .orElseThrow(() -> new AppException(ErrorCode.CART_NOT_FOUND));
    }

    @Override
    public Cart lockForCheckout(CartId cartId) {
        Cart cart = carts.lockById(cartId)
                .orElseThrow(() -> new AppException(ErrorCode.CART_NOT_FOUND));
        cart.requireMutable(clock.instant());
        pricing.refresh(cart);
        cart.lockForCheckout(clock.instant());
        return carts.save(cart);
    }

    @Override
    public Cart unlockFromCheckout(CartId cartId) {
        Cart cart = carts.lockById(cartId)
                .orElseThrow(() -> new AppException(ErrorCode.CART_NOT_FOUND));
        cart.unlockFromCheckout();
        return carts.save(cart);
    }

    @Override
    public Cart completeCheckout(CartId cartId, OrderId orderId) {
        Cart cart = carts.lockById(cartId)
                .orElseThrow(() -> new AppException(ErrorCode.CART_NOT_FOUND));
        cart.completeCheckout(orderId);
        return carts.save(cart);
    }
}

