package com.abug.order.application.port.in;

import com.abug.order.domain.model.Order;
import com.abug.order.domain.valueobject.UserId;
import com.abug.order.domain.valueobject.CartId;
import com.abug.order.domain.valueobject.ProductId;
import com.abug.order.domain.valueobject.VariantId;

import java.util.List;
import java.util.Map;

public interface PlaceOrderUseCase {
    Order placeFromSnapshot(CreateOrderFromSnapshotCommand command);

    record CreateOrderFromSnapshotCommand(
            CartId cartId,
            String idempotencyKey,
            UserId userId,
            String currencyCode,
            List<SnapshotItem> items,
            SnapshotAddress shippingAddress,
            long discountTotal,
            long shippingTotal,
            long taxTotal,
            String paymentMethod,
            String notes
    ) {
        public CreateOrderFromSnapshotCommand {
            items = items == null ? List.of() : List.copyOf(items);
        }
    }

    record SnapshotItem(
            ProductId productId,
            VariantId variantId,
            String productName,
            String sku,
            String thumbnail,
            Map<String, String> variantOptions,
            long unitPrice,
            int quantity
    ) {}

    record SnapshotAddress(
            String recipientName,
            String phone,
            String addressLine,
            String ward,
            String district,
            String province,
            String countryCode
    ) {}
}
