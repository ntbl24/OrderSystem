package com.abug.order.application.port.in;

import com.abug.order.domain.model.Order;
import com.abug.order.domain.TransactionType;
import com.abug.order.domain.valueobject.OrderId;

import java.util.UUID;

public interface InternalOrderUseCase {
    Order confirmOrder(OrderId id);

    Order cancelOrderBySaga(OrderId id, String reason);

    Order expireOrder(OrderId id);

    Order recordTransaction(OrderId id, RecordTransactionCommand command);

    record RecordTransactionCommand(
            UUID paymentId,
            TransactionType transactionType,
            long amount,
            String currencyCode,
            String referenceId
    ) {}
}

