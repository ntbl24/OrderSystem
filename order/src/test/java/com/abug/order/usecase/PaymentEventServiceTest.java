package com.abug.order.usecase;

import com.abug.order.application.port.in.PaymentEventUseCase.PaymentEvent;
import com.abug.order.application.port.out.OrderRepository;
import com.abug.order.application.port.out.ProductStockPort;
import com.abug.order.application.usecase.PaymentEventService;
import com.abug.order.domain.*;
import com.abug.order.domain.model.Order;
import com.abug.order.domain.model.OrderAddress;
import com.abug.order.domain.model.OrderItem;
import com.abug.order.domain.valueobject.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentEventServiceTest {
    @Mock private OrderRepository orders;
    @Mock private ProductStockPort inventory;

    private final Instant now = Instant.parse("2026-12-05T10:00:00Z");
    private PaymentEventService service;

    @BeforeEach
    void setUp() {
        service = new PaymentEventService(orders, inventory, Clock.fixed(now, ZoneOffset.UTC));
    }

    private Order pendingOrder() {
        OrderItem item = OrderItem.create(ProductId.generate(), VariantId.generate(),
                "Shoe", "SHOE-M", null, Map.of(), 100_000L, 1, now);
        OrderAddress addr = OrderAddress.create("A", "0901234567", "123 Le Loi", null, null, "HCM", "VN", now);
        return Order.createFromSnapshot(UserId.generate(), CartId.of(UUID.randomUUID()), "idem-1",
                "VND", List.of(item), addr, 0L, 30_000L, 0L, "VNPAY", null, now, 900);
    }

    @Test
    void paymentSucceeded_whenPending_shouldConfirmOrderAndRecordSingleTransactionIdempotently() {
        Order order = pendingOrder();
        PaymentId paymentId = PaymentId.of(UUID.randomUUID());
        when(orders.lockById(order.getId())).thenReturn(Optional.of(order));
        when(orders.save(any())).thenAnswer(i -> i.getArgument(0));

        PaymentEvent event = new PaymentEvent(order.getId(), paymentId, BigDecimal.valueOf(130_000L), "VND");
        service.paymentSucceeded(event);
        service.paymentSucceeded(event);

        assertThat(order.getStatus()).isEqualTo(OrderStatus.CONFIRMED);
        assertThat(order.getPaymentStatus()).isEqualTo(PaymentStatus.PAID);
        assertThat(order.capturedAmount()).isEqualTo(130_000L);
        assertThat(order.getTransactions()).hasSize(1);
        verify(inventory, times(1)).settle(eq(order.getId()), anyList(), eq("CONSUMED"));
    }
}
