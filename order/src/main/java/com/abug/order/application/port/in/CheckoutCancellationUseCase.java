package com.abug.order.application.port.in;

import com.abug.order.domain.valueobject.OrderId;

/**
 * Narrow inbound port allowing order cancellation/expiry workflows to delegate
 * active checkout sagas without depending on the orchestrator implementation.
 */
public interface CheckoutCancellationUseCase {
    boolean requestCancel(OrderId orderId);
}
