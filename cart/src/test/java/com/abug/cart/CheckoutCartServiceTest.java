package com.abug.cart;

import com.abug.cart.application.port.out.CartRepository;
import com.abug.cart.application.usecase.*;
import com.abug.cart.common.exception.AppException;
import com.abug.cart.domain.CartStatus;
import com.abug.cart.domain.model.Cart;
import com.abug.cart.domain.valueobject.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import java.time.*;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CheckoutCartServiceTest {
    @Mock CartRepository carts;
    @Mock CartPricingService pricing;
    final Instant now=Instant.parse("2026-12-05T10:00:00Z");
    final UUID owner=UUID.fromString("00000000-0000-0000-0000-000000000001");
    final UUID next=UUID.fromString("00000000-0000-0000-0000-000000000002");
    Cart cart;
    CheckoutCartService service;
    @BeforeEach void setup() {
        cart=Cart.createForUser(UserId.of(next),"VND",now.plusSeconds(3600));
        cart.addItem(ProductId.of(owner),VariantId.of(owner),"Running shoe","SHOE-M",null,Map.of(),100000,1,now);
        service=new CheckoutCartService(carts,pricing,Clock.fixed(now,ZoneOffset.UTC));
    }
    void load() { when(carts.lockById(cart.getId())).thenReturn(Optional.of(cart)); }
    @Test void acceptedLockFreezesSnapshotAndRetryDoesNotReprice() {
        load(); when(carts.save(cart)).thenReturn(cart);
        assertThat(service.lock(cart.getId().value(),owner,next,null,100000,"VND").accepted()).isTrue();
        assertThat(service.lock(cart.getId().value(),owner,next,999L,5,"USD").accepted()).isTrue();
        verify(pricing,times(1)).refresh(cart); verify(carts,times(1)).save(cart);
        assertThat(cart.getCheckoutOwnerId()).isEqualTo(owner);
    }
    @Test void changedPriceIsSavedWithoutLocking() {
        load(); when(carts.save(cart)).thenReturn(cart);
        doAnswer(call -> { cart.refreshItemSnapshot(VariantId.of(owner),ProductId.of(owner),"Running shoe","SHOE-M",null,Map.of(),120000); return null; }).when(pricing).refresh(cart);
        var result=service.lock(cart.getId().value(),owner,next,null,100000,"VND");
        assertThat(result.accepted()).isFalse(); assertThat(result.code()).isEqualTo("PRICE_CHANGED");
        assertThat(result.cart().getTotal()).isEqualTo(120000);
        assertThat(cart.getStatus()).isEqualTo(CartStatus.ACTIVE); verify(carts).save(cart);
    }
    @Test void wrongVersionDoesNotFetchCatalog() {
        load(); var result=service.lock(cart.getId().value(),owner,next,2L,100000,"VND");
        assertThat(result.code()).isEqualTo("VERSION_CHANGED"); verifyNoInteractions(pricing);
        verify(carts,never()).save(any());
    }
    @Test void wrongBuyerRejectedBeforePricing() {
        load(); assertThatThrownBy(() -> service.lock(cart.getId().value(),owner,owner,null,100000,"VND")).isInstanceOf(AppException.class);
        verifyNoInteractions(pricing);
    }
    @Test void anotherOwnerCannotAcquireFrozenCart() {
        cart.lockForCheckout(owner,now); load();
        assertThatThrownBy(() -> service.lock(cart.getId().value(),next,next,null,100000,"VND")).isInstanceOf(AppException.class);
        verifyNoInteractions(pricing);
    }
    @Test void legacyCompletionUnlockRefreshAndExpiryCannotBypassOwner() {
        cart.lockForCheckout(owner,now);
        assertThatThrownBy(cart::unlockFromCheckout).isInstanceOf(AppException.class);
        assertThatThrownBy(() -> cart.completeCheckout(OrderId.of(next))).isInstanceOf(AppException.class);
        assertThatThrownBy(cart::markExpired).isInstanceOf(AppException.class);
        assertThatThrownBy(() -> cart.refreshItemSnapshot(VariantId.of(owner),ProductId.of(owner),"Changed","SKU",null,Map.of(),1)).isInstanceOf(AppException.class);
    }
    @Test void staleUnlockCannotAffectNewOwnerAndCompletionIsIdempotent() {
        cart.lockForCheckout(owner,now); cart.unlockFromCheckout(owner,next); cart.unlockFromCheckout(owner,next);
        cart.lockForCheckout(next,now);
        assertThatThrownBy(() -> cart.unlockFromCheckout(owner,next)).isInstanceOf(AppException.class);
        cart.completeCheckout(next,next,OrderId.of(owner)); cart.completeCheckout(next,next,OrderId.of(owner));
        assertThat(cart.getStatus()).isEqualTo(CartStatus.COMPLETED);
        assertThatThrownBy(() -> cart.completeCheckout(next,next,OrderId.of(next))).isInstanceOf(AppException.class);
    }
    @Test void completedCartCleanupAcknowledgesMatchingOrderWithoutMakingMutable() {
        cart.lockForCheckout(owner,now); cart.completeCheckout(owner,next,OrderId.of(next));
        cart.unlockFromCheckout(owner,next,OrderId.of(next));
        assertThat(cart.getStatus()).isEqualTo(CartStatus.COMPLETED);
        assertThatThrownBy(() -> cart.unlockFromCheckout(owner,next,OrderId.of(owner))).isInstanceOf(AppException.class);
        assertThatThrownBy(() -> cart.unlockFromCheckout(next,next,OrderId.of(next))).isInstanceOf(AppException.class);
        assertThatThrownBy(() -> cart.clearItems(now)).isInstanceOf(AppException.class);
    }
    @Test void cleanedUpOwnerCannotRelockOnDelayedRetry() {
        cart.lockForCheckout(owner,now); cart.unlockFromCheckout(owner,next); load();
        assertThatThrownBy(() -> service.lock(cart.getId().value(),owner,next,null,100000,"VND")).isInstanceOf(AppException.class);
        verifyNoInteractions(pricing);
    }
}
