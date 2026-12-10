package com.abug.fulfillment.infrastructure.messaging;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class OrderFulfillmentEvents {

    private OrderFulfillmentEvents() {
    }

    public record OrderFulfillmentEligiblePayload(
            UUID orderId,
            String orderNumber,
            UUID buyerId,
            Instant eligibleAt,
            ShippingAddressSnapshot shippingAddress,
            ShippingMethodSnapshot shippingMethod,
            List<OrderItemSnapshot> items,
            List<ReservationAllocationSnapshot> reservationAllocations,
            List<LocationSnapshot> locations
    ) {
    }

    public record ShippingAddressSnapshot(
            String recipientName,
            String phone,
            String addressLine,
            String ward,
            String district,
            String province,
            String countryCode,
            String postalCode
    ) {
    }

    public record ShippingMethodSnapshot(
            UUID shippingOptionId,
            String code,
            String name,
            long fee,
            String currencyCode,
            String providerData
    ) {
    }

    public record OrderItemSnapshot(
            UUID orderItemId,
            UUID productId,
            UUID variantId,
            String sku,
            String productName,
            int quantity,
            boolean requiresShipping
    ) {
    }

    public record ReservationAllocationSnapshot(
            UUID reservationId,
            UUID orderItemId,
            UUID inventoryItemId,
            UUID locationId,
            int quantity
    ) {
    }

    public record LocationSnapshot(
            UUID locationId,
            String code,
            String name,
            String contactName,
            String phone,
            String addressLine,
            String ward,
            String district,
            String province,
            String countryCode,
            String postalCode,
            Long snapshotVersion
    ) {
    }

    public record OrderCanceledPayload(
            UUID orderId,
            String reason
    ) {
    }
}

