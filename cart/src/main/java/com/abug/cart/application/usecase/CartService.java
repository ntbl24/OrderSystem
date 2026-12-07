package com.abug.cart.application.usecase;

import com.abug.cart.application.port.in.CartUseCase;
import com.abug.cart.application.port.out.CartRepository;
import com.abug.cart.application.port.out.ProductCatalogPort;
import com.abug.cart.common.exception.AppException;
import com.abug.cart.common.exception.ErrorCode;
import com.abug.cart.domain.*;
import com.abug.cart.domain.model.Cart;
import com.abug.cart.domain.model.CartAddress;
import com.abug.cart.domain.valueobject.CartId;
import com.abug.cart.domain.valueobject.CartItemId;
import com.abug.cart.domain.valueobject.UserId;
import com.abug.cart.domain.valueobject.VariantId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

@Service
@Transactional
public class CartService implements CartUseCase {
    private final CartAccessService access;
    private final CartRepository carts;
    private final CartPricingService pricing;
    private final Clock clock;
    private final String defaultCurrency;
    private final long ttlHours;

    public CartService(
            CartAccessService access,
            CartRepository carts,
            CartPricingService pricing,
            Clock clock,
            @Value("${app.cart.default-currency:VND}") String defaultCurrency,
            @Value("${app.cart.ttl-hours:168}") long ttlHours
    ) {
        this.access = access;
        this.carts = carts;
        this.pricing = pricing;
        this.clock = clock;
        this.defaultCurrency = defaultCurrency;
        this.ttlHours = ttlHours;
    }

    @Override
    public Cart createCart(CreateCartCommand command) {
        UserId buyerId = access.currentBuyerId();
        if (carts.findActiveByUserId(buyerId).isPresent()) {
            throw new AppException(ErrorCode.CART_EXISTED);
        }

        String currency = (command != null && command.currencyCode() != null && !command.currencyCode().isBlank())
                ? command.currencyCode()
                : defaultCurrency;
        Instant now = clock.instant();
        Cart cart = Cart.createForUser(buyerId, currency, now.plus(ttlHours, ChronoUnit.HOURS));

        List<AddCartItemCommand> initialItems = command == null || command.items() == null ? List.of() : command.items();
        if (!initialItems.isEmpty()) {
            List<VariantId> variantIds = initialItems.stream().map(AddCartItemCommand::variantId).toList();
            Map<VariantId, ProductCatalogPort.VariantSnapshot> snapshots = pricing.fetchActiveVariants(variantIds);
            for (AddCartItemCommand item : initialItems) {
                ProductCatalogPort.VariantSnapshot s = snapshots.get(item.variantId());
                cart.addItem(
                        s.productId(),
                        s.variantId(),
                        s.title(),
                        s.sku(),
                        s.thumbnail(),
                        s.variantOptions(),
                        s.unitPrice(),
                        item.quantity(),
                        now
                );
            }
        }
        return carts.save(cart);
    }

    @Override
    @Transactional(readOnly = true)
    public Cart getCart(CartId cartId) {
        return access.byId(cartId);
    }

    @Override
    @Transactional(readOnly = true)
    public Cart getActiveCart() {
        UserId buyerId = access.currentBuyerId();
        return carts.findActiveByUserId(buyerId)
                .orElseThrow(() -> new AppException(ErrorCode.CART_NOT_FOUND));
    }

    @Override
    public Cart addItem(CartId cartId, AddCartItemCommand command) {
        Cart cart = access.byId(cartId);
        Instant now = clock.instant();
        cart.requireMutable(now);

        ProductCatalogPort.VariantSnapshot s = pricing.requireActiveVariant(command.variantId());
        cart.addItem(
                s.productId(),
                s.variantId(),
                s.title(),
                s.sku(),
                s.thumbnail(),
                s.variantOptions(),
                s.unitPrice(),
                command.quantity(),
                now
        );
        return carts.save(cart);
    }

    @Override
    public Cart updateItemQuantity(CartId cartId, CartItemId itemId, int quantity) {
        Cart cart = access.byId(cartId);
        cart.updateItemQuantity(itemId, quantity, clock.instant());
        return carts.save(cart);
    }

    @Override
    public Cart removeItem(CartId cartId, CartItemId itemId) {
        Cart cart = access.byId(cartId);
        cart.removeItem(itemId, clock.instant());
        return carts.save(cart);
    }

    @Override
    public Cart clearCart(CartId cartId) {
        Cart cart = access.byId(cartId);
        cart.clearItems(clock.instant());
        return carts.save(cart);
    }

    @Override
    public Cart setAddress(CartId cartId, SetCartAddressCommand command) {
        Cart cart = access.byId(cartId);
        CartAddress address = CartAddress.create(
                command.recipientName(),
                command.phone(),
                command.addressLine(),
                command.ward(),
                command.district(),
                command.province(),
                command.countryCode(),
                command.addressType()
        );
        cart.setAddress(address, clock.instant());
        return carts.save(cart);
    }

    @Override
    public void deleteCart(CartId cartId) {
        Cart cart = access.byId(cartId);
        if (cart.getStatus() == CartStatus.CHECKOUT_PENDING) {
            throw new AppException(ErrorCode.CART_LOCKED);
        }
        carts.deleteById(cart.getId());
    }
}

