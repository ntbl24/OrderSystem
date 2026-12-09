package com.abug.order.application.port.in;

import java.util.UUID;

/**
 * Narrow inbound port allowing order cancellation/expiry workflows to delegate
 * active checkout sagas without depending on the orchestrator implementation.
 */
public interface CheckoutCancellationUseCase {
    boolean requestCancel(UUID orderId);
}
