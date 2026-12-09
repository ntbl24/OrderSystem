package com.abug.order.application.usecase;

import com.abug.order.application.port.in.PlaceOrderUseCase;
import com.abug.order.application.port.out.OrderRepository;
import com.abug.order.common.exception.AppException;
import com.abug.order.common.exception.ErrorCode;
import com.abug.order.domain.model.Order;
import com.abug.order.domain.model.OrderAddress;
import com.abug.order.domain.model.OrderItem;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Service
public class PlaceOrderService implements PlaceOrderUseCase {
    private final OrderRepository orders;
    private final Clock clock;
    private final String defaultCurrency;
    private final long paymentExpirySeconds;

    public PlaceOrderService(
            OrderRepository orders,
            Clock clock,
            @Value("${app.order.default-currency:VND}") String defaultCurrency,
            @Value("${app.order.payment-expiry-seconds:900}") long paymentExpirySeconds
    ) {
        this.orders = orders;
        this.clock = clock;
        this.defaultCurrency = defaultCurrency;
        this.paymentExpirySeconds = paymentExpirySeconds;
    }

    @Override
    @Transactional
    public Order placeFromSnapshot(CreateOrderFromSnapshotCommand command) {
        if (command.idempotencyKey() == null || command.idempotencyKey().isBlank()) {
            throw new AppException(ErrorCode.INVALID_INPUT, "Idempotency key is required");
        }
        String key = command.idempotencyKey().trim();

        Optional<Order> byKey = orders.findByIdempotencyKey(key);
        if (byKey.isPresent()) {
            Order existing = byKey.get();
            if (!existing.getCartId().equals(command.cartId())) {
                throw new AppException(ErrorCode.IDEMPOTENCY_CONFLICT);
            }
            return existing;
        }

        if (orders.findByCartId(command.cartId()).isPresent()) {
            throw new AppException(ErrorCode.ORDER_EXISTED);
        }

        Instant now = clock.instant();
        String currency = (command.currencyCode() == null || command.currencyCode().isBlank())
                ? defaultCurrency
                : command.currencyCode();

        List<OrderItem> items = command.items().stream()
                .map(i -> OrderItem.create(
                        i.productId(),
                        i.variantId(),
                        i.productName(),
                        i.sku(),
                        i.thumbnail(),
                        i.variantOptions(),
                        i.unitPrice(),
                        i.quantity(),
                        now
                ))
                .toList();

        SnapshotAddress addr = command.shippingAddress();
        if (addr == null) {
            throw new AppException(ErrorCode.INVALID_INPUT, "Shipping address is required");
        }
        OrderAddress shippingAddress = OrderAddress.create(
                addr.recipientName(),
                addr.phone(),
                addr.addressLine(),
                addr.ward(),
                addr.district(),
                addr.province(),
                addr.countryCode(),
                now
        );

        Order order = Order.createFromSnapshot(
                command.userId(),
                command.cartId(),
                key,
                currency,
                items,
                shippingAddress,
                command.discountTotal(),
                command.shippingTotal(),
                command.taxTotal(),
                command.paymentMethod(),
                command.notes(),
                now,
                paymentExpirySeconds
        );

        try {
            return orders.save(order);
        } catch (AppException ex) {
            if (ex.getErrorCode() == ErrorCode.ORDER_EXISTED) {
                Optional<Order> concurrent = orders.findByIdempotencyKey(key);
                if (concurrent.isPresent() && concurrent.get().getCartId().equals(command.cartId())) {
                    return concurrent.get();
                }
            }
            throw ex;
        }
    }
}
