package com.abug.order.application.port.in;

import com.abug.order.domain.valueobject.CartId;
import java.time.Instant;
import java.util.UUID;

public interface CheckoutUseCase {
    View checkout(String key, Command command);
    View get(UUID id);
    record Command(CartId cartId, Long expectedVersion, long expectedTotal, String currencyCode, String provider, String notes) {}
    record View(UUID checkoutId, UUID orderId, UUID paymentId, String state, String step,
            String checkoutUrl, Instant expiresAt, String error, String orderStatus, String paymentStatus) {}
}
