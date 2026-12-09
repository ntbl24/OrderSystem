package com.abug.order.usecase;

import com.abug.order.application.port.out.OrderRepository;
import com.abug.order.application.usecase.PayableOrderService;
import com.abug.order.common.exception.AppException;
import com.abug.order.common.exception.ErrorCode;
import com.abug.order.domain.model.Order;
import com.abug.order.domain.model.OrderAddress;
import com.abug.order.domain.model.OrderItem;
import com.abug.order.domain.valueobject.*;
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
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PayableOrderQueryServiceTest {
    @Mock private OrderRepository orders;

    private final Instant now = Instant.parse("2026-12-05T10:00:00Z");
    private PayableOrderService service;

    @BeforeEach
    void setUp() {
        service = new PayableOrderService(orders, Clock.fixed(now, ZoneOffset.UTC));
    }

    @Test
    void lockForPayment_whenOwnedAndPending_shouldReturnPayableOrder() {
        UserId buyerId = UserId.generate();
        OrderItem item = OrderItem.create(ProductId.generate(), VariantId.generate(),
                "Shoe", "SHOE-M", null, Map.of(), 100_000L, 1, now);
        OrderAddress addr = OrderAddress.create("A", "0901234567", "123 Le Loi", null, null, "HCM", "VN", now);
        Order order = Order.createFromSnapshot(buyerId, CartId.of(UUID.randomUUID()), "idem-1",
                "VND", List.of(item), addr, 0L, 30_000L, 0L, "VNPAY", null, now, 900);
        when(orders.lockById(order.getId())).thenReturn(Optional.of(order));

        var payable = service.lockForPayment(order.getId(), buyerId);

        assertThat(payable.amount()).isEqualByComparingTo("130000");
        assertThat(payable.currency()).isEqualTo("VND");
    }

    @Test
    void lockForPayment_whenForeignBuyer_shouldThrowOrderNotFound() {
        UserId ownerId = UserId.generate();
        OrderItem item = OrderItem.create(ProductId.generate(), VariantId.generate(),
                "Shoe", "SHOE-M", null, Map.of(), 100_000L, 1, now);
        OrderAddress addr = OrderAddress.create("A", "0901234567", "123 Le Loi", null, null, "HCM", "VN", now);
        Order order = Order.createFromSnapshot(ownerId, CartId.of(UUID.randomUUID()), "idem-1",
                "VND", List.of(item), addr, 0L, 30_000L, 0L, "VNPAY", null, now, 900);
        when(orders.lockById(order.getId())).thenReturn(Optional.of(order));

        assertThatThrownBy(() -> service.lockForPayment(order.getId(), UserId.generate()))
                .isInstanceOfSatisfying(AppException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.ORDER_NOT_FOUND));
    }
}
