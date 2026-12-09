package com.abug.cart.application.usecase;

import com.abug.cart.application.port.out.CartRepository;
import com.abug.cart.common.exception.AppException;
import com.abug.cart.common.exception.ErrorCode;
import com.abug.cart.domain.CartStatus;
import com.abug.cart.domain.model.Cart;
import com.abug.cart.domain.valueobject.CartId;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Clock;
import java.util.Objects;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name="app.checkout.enabled", havingValue="true")
public class CheckoutCartService {
    private final CartRepository carts;
    private final CartPricingService pricing;
    private final Clock clock;
    public record LockResult(boolean accepted, String code, Cart cart) {}

    @Transactional
    public LockResult lock(UUID id, UUID owner, UUID buyer, Long version, long total, String currency) {
        Objects.requireNonNull(owner);
        Cart cart = carts.lockById(new CartId(id)).orElseThrow(() -> new AppException(ErrorCode.CART_NOT_FOUND));
        cart.requireBuyer(buyer);
        if (cart.getStatus() == CartStatus.CHECKOUT_PENDING && owner.equals(cart.getCheckoutOwnerId()))
            return new LockResult(true, "ACCEPTED", cart);
        if (owner.equals(cart.getCheckoutOwnerId())) throw new AppException(ErrorCode.CART_NOT_ACTIVE);
        cart.requireMutable(clock.instant());
        if (!Objects.equals(version, cart.getRowVersion())) return new LockResult(false, "VERSION_CHANGED", cart);
        pricing.refresh(cart);
        if (cart.getTotal() != total || !cart.getCurrencyCode().equals(currency))
            return new LockResult(false, "PRICE_CHANGED", carts.save(cart));
        cart.lockForCheckout(owner, clock.instant());
        return new LockResult(true, "ACCEPTED", carts.save(cart));
    }
}
