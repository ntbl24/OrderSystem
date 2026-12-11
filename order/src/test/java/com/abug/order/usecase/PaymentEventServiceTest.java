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
        var clock = Clock.fixed(now, ZoneOffset.UTC);
        service = new PaymentEventService(
                new com.abug.order.application.usecase.PaymentCaptureService(orders, inventory, clock),
                new com.abug.order.application.usecase.PaymentRefundService(orders, clock));
    }

    private Order pendingOrder() {
        OrderItem item = OrderItem.create(ProductId.generate(), VariantId.generate(),
                "Shoe", "SHOE-M", null, Map.of(), 100_000L, 1, now);
        OrderAddress addr = OrderAddress.create("A", "0901234567", "123 Le Loi", null, null, "HCM", "VN", now);
        return Order.createFromSnapshot(UserId.generate(), CartId.of(UUID.randomUUID()), "idem-1",
                "VND", List.of(item), addr, 0L, 30_000L, 0L, "VNPAY", null, now, 900);
    }

    @Test
    void paymentSucceeded_whenPending_shouldWaitForFullPaymentAndUseStableTransactionIdentity() {
        Order order = pendingOrder();
        PaymentId paymentId = PaymentId.of(UUID.randomUUID());
        when(orders.lockById(order.getId())).thenReturn(Optional.of(order));
        when(orders.save(any())).thenAnswer(i -> i.getArgument(0));

        PaymentEvent partial = new PaymentEvent(order.getId(), paymentId, BigDecimal.valueOf(50_000L), "VND", "capture-1");
        PaymentEvent remainder = new PaymentEvent(order.getId(), paymentId, BigDecimal.valueOf(80_000L), "VND", "capture-2");
        service.paymentSucceeded(partial);
        service.paymentSucceeded(partial);

        assertThat(order.getStatus()).isEqualTo(OrderStatus.PENDING);
        assertThat(order.getPaymentStatus()).isEqualTo(PaymentStatus.PARTIALLY_PAID);
        assertThat(order.capturedAmount()).isEqualTo(50_000L);
        verify(inventory, never()).settle(any(), anyList(), anyString());

        service.paymentSucceeded(remainder);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CONFIRMED);
        assertThat(order.getPaymentStatus()).isEqualTo(PaymentStatus.PAID);
        assertThat(order.capturedAmount()).isEqualTo(130_000L);
        assertThat(order.getTransactions()).hasSize(2);
        verify(inventory, times(1)).settle(eq(order.getId()), anyList(), eq("CONSUMED"));
    }

    @Test
    void paymentRefunded_whenDistinctRefundTransactionsArrive_shouldRecordBothWithoutRestocking() {
        Order order = pendingOrder();
        PaymentId paymentId = PaymentId.of(UUID.randomUUID());
        when(orders.lockById(order.getId())).thenReturn(Optional.of(order));
        when(orders.save(any())).thenAnswer(i -> i.getArgument(0));
        service.paymentSucceeded(new PaymentEvent(order.getId(), paymentId,
                BigDecimal.valueOf(130_000L), "VND", "capture-1"));

        service.paymentRefunded(new PaymentEvent(order.getId(), paymentId,
                BigDecimal.valueOf(10_000L), "VND", "refund-1"));
        service.paymentRefunded(new PaymentEvent(order.getId(), paymentId,
                BigDecimal.valueOf(20_000L), "VND", "refund-2"));

        assertThat(order.refundedAmount()).isEqualTo(30_000L);
        assertThat(order.getTransactions()).hasSize(3);
        assertThat(order.getPaymentStatus()).isEqualTo(PaymentStatus.PARTIALLY_REFUNDED);
        verify(inventory, times(1)).settle(eq(order.getId()), anyList(), eq("CONSUMED"));
        verify(inventory, never()).settle(eq(order.getId()), anyList(), eq("RETURNED"));
    }
}
