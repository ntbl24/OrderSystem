package com.abug.order.usecase;

import com.abug.order.application.port.in.PlaceOrderUseCase.*;
import com.abug.order.application.port.out.OrderRepository;
import com.abug.order.application.usecase.PlaceOrderService;
import com.abug.order.common.exception.AppException;
import com.abug.order.common.exception.ErrorCode;
import com.abug.order.domain.model.Order;
import com.abug.order.domain.OrderStatus;
import com.abug.order.domain.PaymentStatus;
import com.abug.order.domain.valueobject.UserId;
import com.abug.order.domain.valueobject.CartId;
import com.abug.order.domain.valueobject.ProductId;
import com.abug.order.domain.valueobject.VariantId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PlaceOrderServiceTest {
    @Mock
    private OrderRepository orders;

    private final Instant now = Instant.parse("2026-12-05T10:00:00Z");
    private PlaceOrderService service;

    @BeforeEach
    void setUp() {
        service = new PlaceOrderService(orders, Clock.fixed(now, ZoneOffset.UTC), "VND", 900);
    }

    private CreateOrderFromSnapshotCommand sampleCommand(CartId cartId, String key) {
        return new CreateOrderFromSnapshotCommand(
                cartId,
                key,
                UserId.generate(),
                "VND",
                List.of(new SnapshotItem(
                        ProductId.generate(),
                        VariantId.generate(),
                        "Running Shoe - M",
                        "SHOE-M",
                        null,
                        Map.of("Size", "M"),
                        150_000L,
                        2
                )),
                new SnapshotAddress("Nguyen Van A", "0901234567", "123 Le Loi", "Ben Nghe", "District 1", "HCM", "VN"),
                10_000L,
                30_000L,
                0L,
                "VNPAY",
                "Deliver in morning"
        );
    }

    @Test
    void placeFromSnapshot_whenValid_shouldComputeTotalsAndPersistPendingOrder() {
        CartId cartId = CartId.of(UUID.randomUUID());
        when(orders.findByIdempotencyKey("key-1")).thenReturn(Optional.empty());
        when(orders.findByCartId(cartId)).thenReturn(Optional.empty());
        when(orders.save(any())).thenAnswer(i -> i.getArgument(0));

        Order order = service.placeFromSnapshot(sampleCommand(cartId, "key-1"));

        assertThat(order.getStatus()).isEqualTo(OrderStatus.PENDING);
        assertThat(order.getPaymentStatus()).isEqualTo(PaymentStatus.UNPAID);
        assertThat(order.getSubtotal()).isEqualTo(300_000L);
        assertThat(order.getTotal()).isEqualTo(320_000L);
        assertThat(order.getExpiresAt()).isEqualTo(now.plusSeconds(900));
        assertThat(order.getItems()).hasSize(1);
    }

    @Test
    void placeFromSnapshot_whenSameIdempotencyKeyAndCart_shouldReturnExistingOrder() {
        CartId cartId = CartId.of(UUID.randomUUID());
        when(orders.findByIdempotencyKey("key-1")).thenReturn(Optional.empty());
        when(orders.findByCartId(cartId)).thenReturn(Optional.empty());
        when(orders.save(any())).thenAnswer(i -> i.getArgument(0));
        Order first = service.placeFromSnapshot(sampleCommand(cartId, "key-1"));

        when(orders.findByIdempotencyKey("key-1")).thenReturn(Optional.of(first));
        Order second = service.placeFromSnapshot(sampleCommand(cartId, "key-1"));

        assertThat(second).isSameAs(first);
        verify(orders, times(1)).save(any());
    }

    @Test
    void placeFromSnapshot_whenSameIdempotencyKeyDifferentCart_shouldThrowConflict() {
        CartId cart1 = CartId.of(UUID.randomUUID());
        CartId cart2 = CartId.of(UUID.randomUUID());
        when(orders.findByIdempotencyKey("key-1")).thenReturn(Optional.empty());
        when(orders.findByCartId(cart1)).thenReturn(Optional.empty());
        when(orders.save(any())).thenAnswer(i -> i.getArgument(0));
        Order first = service.placeFromSnapshot(sampleCommand(cart1, "key-1"));

        when(orders.findByIdempotencyKey("key-1")).thenReturn(Optional.of(first));
        assertThatThrownBy(() -> service.placeFromSnapshot(sampleCommand(cart2, "key-1")))
                .isInstanceOfSatisfying(AppException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.IDEMPOTENCY_CONFLICT));
    }
}
