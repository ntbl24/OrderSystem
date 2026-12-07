package com.abug.cart;

import com.abug.cart.common.exception.AppException;
import com.abug.cart.common.exception.ErrorCode;
import com.abug.cart.domain.*;
import com.abug.cart.domain.model.Cart;
import com.abug.cart.domain.model.CartAddress;
import com.abug.cart.domain.valueobject.OrderId;
import com.abug.cart.domain.valueobject.ProductId;
import com.abug.cart.domain.valueobject.UserId;
import com.abug.cart.domain.valueobject.VariantId;
import com.abug.cart.infrastructure.persistence.JpaCartAdapter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@Import(JpaCartAdapter.class)
class JpaCartAdapterTest {
    @Autowired
    private JpaCartAdapter adapter;

    private final Instant now = Instant.parse("2026-12-05T10:00:00Z");

    @Test
    void saveAndReload_whenCartHasItemsAndAddress_shouldPersistAllFieldsAndVersion() {
        UserId userId = UserId.generate();
        Cart cart = Cart.createForUser(userId, "VND", now.plusSeconds(3600));
        cart.addItem(ProductId.generate(), VariantId.generate(), "Shoe M", "SHOE-M",
                "https://img.example/1.jpg", Map.of("Size", "M", "Color", "Black"), 150_000L, 2, now);
        cart.setAddress(CartAddress.create(
                "Nguyen Van A", "0901234567", "123 Le Loi", "Ben Nghe", "District 1", "HCM", "VN", AddressType.SHIPPING), now);

        Cart saved = adapter.save(cart);

        assertThat(saved.getRowVersion()).isNotNull();
        assertThat(saved.getItems()).hasSize(1);
        assertThat(saved.getItems().getFirst().getVariantOptions()).containsEntry("Size", "M");
        assertThat(saved.getAddresses()).hasSize(1);
        assertThat(saved.getTotal()).isEqualTo(300_000L);

        Cart reloaded = adapter.findById(saved.getId()).orElseThrow();
        assertThat(reloaded.getSubtotal()).isEqualTo(300_000L);
        assertThat(reloaded.getShippingAddress()).isPresent();
    }

    @Test
    void save_whenDuplicateActiveCartForSameUser_shouldThrowCartExisted() {
        UserId userId = UserId.generate();
        adapter.save(Cart.createForUser(userId, "VND", now.plusSeconds(3600)));

        Cart duplicate = Cart.createForUser(userId, "VND", now.plusSeconds(3600));
        assertThatThrownBy(() -> adapter.save(duplicate))
                .isInstanceOfSatisfying(AppException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.CART_EXISTED));
    }

    @Test
    void save_afterPreviousCartCompleted_shouldAllowNewActiveCartForUser() {
        UserId userId = UserId.generate();
        Cart first = Cart.createForUser(userId, "VND", now.plusSeconds(3600));
        first.addItem(ProductId.generate(), VariantId.generate(), "Shoe", "SHOE-M", null, Map.of(), 100_000L, 1, now);
        first = adapter.save(first);
        first.lockForCheckout(now);
        first = adapter.save(first);
        first.completeCheckout(OrderId.of(UUID.randomUUID()));
        adapter.save(first);

        Cart second = adapter.save(Cart.createForUser(userId, "VND", now.plusSeconds(3600)));
        assertThat(second.getStatus()).isEqualTo(CartStatus.ACTIVE);
    }

    @Test
    void save_whenStaleRowVersion_shouldThrowOptimisticLockingFailure() {
        UserId userId = UserId.generate();
        Cart v1 = adapter.save(Cart.createForUser(userId, "VND", now.plusSeconds(3600)));
        Cart staleCopy = adapter.findById(v1.getId()).orElseThrow();

        v1.addItem(ProductId.generate(), VariantId.generate(), "Shoe", "SHOE-M", null, Map.of(), 100_000L, 1, now);
        adapter.save(v1);

        staleCopy.addItem(ProductId.generate(), VariantId.generate(), "Hat", "HAT-1", null, Map.of(), 50_000L, 1, now);
        assertThatThrownBy(() -> adapter.save(staleCopy))
                .isInstanceOf(ObjectOptimisticLockingFailureException.class);
    }
}

