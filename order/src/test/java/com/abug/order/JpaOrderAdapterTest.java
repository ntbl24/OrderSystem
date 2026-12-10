package com.abug.order;

import com.abug.order.common.exception.AppException;
import com.abug.order.common.exception.ErrorCode;
import com.abug.order.domain.*;
import com.abug.order.domain.model.Order;
import com.abug.order.domain.model.OrderAddress;
import com.abug.order.domain.model.OrderItem;
import com.abug.order.domain.model.OrderTransaction;
import com.abug.order.domain.valueobject.CartId;
import com.abug.order.domain.valueobject.ProductId;
import com.abug.order.domain.valueobject.UserId;
import com.abug.order.domain.valueobject.VariantId;
import com.abug.order.infrastructure.persistence.adapter.JpaOrderAdapter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@Import(JpaOrderAdapter.class)
class JpaOrderAdapterTest {
    @Autowired
    private JpaOrderAdapter adapter;

    private final Instant now = Instant.parse("2026-12-05T10:00:00Z");

    private Order sampleOrder(CartId cartId, String idempotencyKey) {
        OrderItem item = OrderItem.create(ProductId.generate(), VariantId.generate(),
                "Shoe M", "SHOE-M", null, Map.of("Size", "M"), 150_000L, 2, now);
        OrderAddress addr = OrderAddress.create("Nguyen Van A", "0901234567", "123 Le Loi",
                "Ben Nghe", "District 1", "HCM", "VN", now);
        return Order.createFromSnapshot(UserId.generate(), cartId, idempotencyKey, "VND",
                List.of(item), addr, 0L, 30_000L, 0L, "VNPAY", "Note", now, 900);
    }

    @Test
    void saveAndReload_shouldPersistOrderItemsAddressAndTransactions() {
        Order order = sampleOrder(CartId.of(UUID.randomUUID()), "idem-1");
        Order saved = adapter.save(order);

        UUID paymentId = UUID.randomUUID();
        saved.recordTransaction(OrderTransaction.create(
                paymentId, TransactionType.AUTHORIZATION, 330_000L, "VND", "auth_1", now));
        saved.recordTransaction(OrderTransaction.create(
                paymentId, TransactionType.CAPTURE, 330_000L, "VND", "cap_1", now));
        saved.confirm();
        Order updated = adapter.save(saved);

        Order reloaded = adapter.findById(updated.getId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(OrderStatus.CONFIRMED);
        assertThat(reloaded.getPaymentStatus()).isEqualTo(PaymentStatus.PAID);
        assertThat(reloaded.getTransactions()).hasSize(2);
        assertThat(reloaded.capturedAmount()).isEqualTo(330_000L);
        assertThat(reloaded.getItems().getFirst().getVariantOptions()).containsEntry("Size", "M");
        assertThat(reloaded.getShippingAddress().province()).isEqualTo("HCM");
    }

    @Test
    void save_whenDuplicateCartId_shouldThrowOrderExisted() {
        CartId cartId = CartId.of(UUID.randomUUID());
        adapter.save(sampleOrder(cartId, "idem-1"));

        assertThatThrownBy(() -> adapter.save(sampleOrder(cartId, "idem-2")))
                .isInstanceOfSatisfying(AppException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.ORDER_EXISTED));
    }

    @Test
    void save_whenStaleRowVersion_shouldThrowOptimisticLockingFailure() {
        Order v1 = adapter.save(sampleOrder(CartId.of(UUID.randomUUID()), "idem-1"));
        Order staleCopy = adapter.findById(v1.getId()).orElseThrow();

        v1.confirm();
        adapter.save(v1);

        staleCopy.cancel("Late cancel", now);
        assertThatThrownBy(() -> adapter.save(staleCopy))
                .isInstanceOf(ObjectOptimisticLockingFailureException.class);
    }
}

