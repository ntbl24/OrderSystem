package com.abug.cart;

import com.abug.cart.application.port.in.CartUseCase.*;
import com.abug.cart.application.port.out.CartRepository;
import com.abug.cart.application.port.out.CurrentUserPort;
import com.abug.cart.application.port.out.ProductCatalogPort;
import com.abug.cart.application.port.out.ProductCatalogPort.VariantSnapshot;
import com.abug.cart.application.usecase.*;
import com.abug.cart.common.exception.AppException;
import com.abug.cart.common.exception.ErrorCode;
import com.abug.cart.domain.*;
import com.abug.cart.domain.model.Cart;
import com.abug.cart.domain.model.CartItem;
import com.abug.cart.domain.valueobject.OrderId;
import com.abug.cart.domain.valueobject.ProductId;
import com.abug.cart.domain.valueobject.UserId;
import com.abug.cart.domain.valueobject.VariantId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CartServiceTest {
    @Mock CartRepository carts;
    @Mock CurrentUserPort buyer;
    @Mock ProductCatalogPort catalog;

    private final Instant now = Instant.parse("2026-12-05T10:00:00Z");
    private final Clock clock = Clock.fixed(now, ZoneOffset.UTC);
    private final UserId user = UserId.generate();
    private final ProductId product = ProductId.generate();
    private final VariantId variant = VariantId.generate();

    private CartService cartService;
    private InternalCartService internalCartService;

    @BeforeEach
    void setUp() {
        var access = new CartAccessService(buyer, carts);
        var pricing = new CartPricingService(catalog);
        cartService = new CartService(access, carts, pricing, clock, "VND", 168);
        internalCartService = new InternalCartService(carts, pricing, clock);
    }

    private void mockOwner() {
        when(buyer.currentUserId()).thenReturn(user.value());
    }

    private void mockSaving() {
        when(carts.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    private VariantSnapshot activeSnapshot(long price) {
        return new VariantSnapshot(variant, product, "Running Shoe - M", "SHOE-M", null,
                Map.of("Size", "M"), price, true);
    }

    @Test
    void createCart_whenValid_shouldUseServerPriceAndRejectDuplicate() {
        mockOwner();
        mockSaving();
        when(carts.findActiveByUserId(user)).thenReturn(Optional.empty());
        when(catalog.findVariantsByIds(any())).thenReturn(Map.of(variant, activeSnapshot(150_000L)));

        Cart created = cartService.createCart(new CreateCartCommand("VND", List.of(new AddCartItemCommand(variant, 2))));

        assertThat(created.getStatus()).isEqualTo(CartStatus.ACTIVE);
        assertThat(created.getCurrencyCode()).isEqualTo("VND");
        assertThat(created.getSubtotal()).isEqualTo(300_000L);
        assertThat(created.getTotal()).isEqualTo(300_000L);
        assertThat(created.getItems()).hasSize(1);
        assertThat(created.getItems().getFirst().getSku()).isEqualTo("SHOE-M");

        when(carts.findActiveByUserId(user)).thenReturn(Optional.of(created));
        assertThatThrownBy(() -> cartService.createCart(new CreateCartCommand(null, List.of())))
                .isInstanceOfSatisfying(AppException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.CART_EXISTED));
    }

    @Test
    void addItem_whenExistingVariant_shouldAccumulateQuantity() {
        mockOwner();
        mockSaving();
        Cart cart = Cart.createForUser(user, "VND", now.plus(1, ChronoUnit.DAYS));
        cart.addItem(product, variant, "Old", "SHOE-M", null, Map.of(), 100_000L, 2, now);
        when(carts.findById(cart.getId())).thenReturn(Optional.of(cart));
        when(catalog.findVariantById(variant)).thenReturn(Optional.of(activeSnapshot(120_000L)));

        Cart updated = cartService.addItem(cart.getId(), new AddCartItemCommand(variant, 3));

        assertThat(updated.getItems()).hasSize(1);
        assertThat(updated.getItems().getFirst().getQuantity()).isEqualTo(5);
        assertThat(updated.getItems().getFirst().getUnitPrice()).isEqualTo(120_000L);
        assertThat(updated.getTotal()).isEqualTo(600_000L);
    }

    @Test
    void addItem_whenVariantInactive_shouldThrowProductUnavailable() {
        mockOwner();
        Cart cart = Cart.createForUser(user, "VND", now.plus(1, ChronoUnit.DAYS));
        when(carts.findById(cart.getId())).thenReturn(Optional.of(cart));
        when(catalog.findVariantById(variant)).thenReturn(Optional.of(
                new VariantSnapshot(variant, product, "Shoe", "SHOE-M", null, Map.of(), 100_000L, false)));

        assertThatThrownBy(() -> cartService.addItem(cart.getId(), new AddCartItemCommand(variant, 1)))
                .isInstanceOfSatisfying(AppException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.PRODUCT_UNAVAILABLE));
        verify(carts, never()).save(any());
    }

    @Test
    void updateItemQuantity_whenZero_shouldRemoveItem() {
        mockOwner();
        mockSaving();
        Cart cart = Cart.createForUser(user, "VND", now.plus(1, ChronoUnit.DAYS));
        CartItem item = cart.addItem(product, variant, "Shoe", "SHOE-M", null, Map.of(), 100_000L, 2, now);
        when(carts.findById(cart.getId())).thenReturn(Optional.of(cart));

        Cart updated = cartService.updateItemQuantity(cart.getId(), item.getId(), 0);

        assertThat(updated.getItems()).isEmpty();
        assertThat(updated.getTotal()).isZero();
        verifyNoInteractions(catalog);
    }

    @Test
    void setAddress_whenValid_shouldReplaceSameAddressType() {
        mockOwner();
        mockSaving();
        Cart cart = Cart.createForUser(user, "VND", now.plus(1, ChronoUnit.DAYS));
        when(carts.findById(cart.getId())).thenReturn(Optional.of(cart));

        cartService.setAddress(cart.getId(), new SetCartAddressCommand(
                "Nguyen Van A", "0901234567", "123 Le Loi", "Ben Nghe", "District 1", "Ho Chi Minh", "vn", AddressType.SHIPPING));
        Cart updated = cartService.setAddress(cart.getId(), new SetCartAddressCommand(
                "Nguyen Van B", "0909999999", "456 Nguyen Hue", "Ben Nghe", "District 1", "Ho Chi Minh", "VN", AddressType.SHIPPING));

        assertThat(updated.getAddresses()).hasSize(1);
        assertThat(updated.getShippingAddress()).get()
                .satisfies(addr -> {
                    assertThat(addr.recipientName()).isEqualTo("Nguyen Van B");
                    assertThat(addr.countryCode()).isEqualTo("VN");
                });
    }

    @Test
    void operations_whenForeignOwner_shouldThrowCartNotFound() {
        when(buyer.currentUserId()).thenReturn(UserId.generate().value());
        Cart cart = Cart.createForUser(user, "VND", now.plus(1, ChronoUnit.DAYS));
        when(carts.findById(cart.getId())).thenReturn(Optional.of(cart));

        assertThatThrownBy(() -> cartService.getCart(cart.getId()))
                .isInstanceOfSatisfying(AppException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.CART_NOT_FOUND));
        assertThatThrownBy(() -> cartService.deleteCart(cart.getId()))
                .isInstanceOfSatisfying(AppException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.CART_NOT_FOUND));
        verify(carts, never()).save(any());
        verify(carts, never()).deleteById(any());
    }

    @Test
    void checkoutLifecycle_lockRefreshUnlockAndComplete_shouldTransitionCorrectly() {
        mockSaving();
        Cart cart = Cart.createForUser(user, "VND", now.plus(1, ChronoUnit.DAYS));
        cart.addItem(product, variant, "Old Title", "SHOE-M", null, Map.of(), 100_000L, 2, now);
        when(carts.lockById(cart.getId())).thenReturn(Optional.of(cart));
        when(catalog.findVariantsByIds(any())).thenReturn(Map.of(variant, activeSnapshot(110_000L)));

        // Lock refreshes prices and transitions to CHECKOUT_PENDING
        Cart locked = internalCartService.lockForCheckout(cart.getId());
        assertThat(locked.getStatus()).isEqualTo(CartStatus.CHECKOUT_PENDING);
        assertThat(locked.getTotal()).isEqualTo(220_000L);

        // Buyer cannot mutate while locked
        mockOwner();
        when(carts.findById(cart.getId())).thenReturn(Optional.of(locked));
        assertThatThrownBy(() -> cartService.addItem(cart.getId(), new AddCartItemCommand(variant, 1)))
                .isInstanceOfSatisfying(AppException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.CART_LOCKED));

        // Unlock returns to ACTIVE
        Cart unlocked = internalCartService.unlockFromCheckout(cart.getId());
        assertThat(unlocked.getStatus()).isEqualTo(CartStatus.ACTIVE);

        // Re-lock and complete
        internalCartService.lockForCheckout(cart.getId());
        OrderId orderId = OrderId.of(java.util.UUID.randomUUID());
        Cart completed = internalCartService.completeCheckout(cart.getId(), orderId);
        assertThat(completed.getStatus()).isEqualTo(CartStatus.COMPLETED);
        assertThat(completed.getOrderId()).isEqualTo(orderId);

        // Idempotent complete with same orderId
        Cart completedAgain = internalCartService.completeCheckout(cart.getId(), orderId);
        assertThat(completedAgain.getStatus()).isEqualTo(CartStatus.COMPLETED);
    }

    @Test
    void lockForCheckout_whenEmptyCart_shouldThrowCartEmpty() {
        Cart cart = Cart.createForUser(user, "VND", now.plus(1, ChronoUnit.DAYS));
        when(carts.lockById(cart.getId())).thenReturn(Optional.of(cart));

        assertThatThrownBy(() -> internalCartService.lockForCheckout(cart.getId()))
                .isInstanceOfSatisfying(AppException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.CART_EMPTY));
        verify(carts, never()).save(any());
    }
}
