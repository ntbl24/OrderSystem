package com.abug.order.application.port.out;

import com.abug.order.application.port.in.PlaceOrderUseCase.*;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public interface CheckoutCartPort {
    LockedCart lock(UUID checkoutId, UUID buyerId, UUID cartId, long expectedVersion, long expectedTotal, String currencyCode);
    record LockedCart(boolean accepted, String code, CartSnapshot cart) {}
    record CartSnapshot(UUID id, UUID userId, String currencyCode, String status, long total,
            long discountTotal, long shippingTotal, long taxTotal, Long rowVersion,
            List<Item> items, List<Address> addresses) {}
    record Item(UUID id, UUID productId, UUID variantId, String title, String sku, String thumbnail,
            Map<String,String> variantOptions, long unitPrice, int quantity) {}
    record Address(String recipientName, String phone, String addressLine, String ward,
            String district, String province, String countryCode, String addressType) {}
}
