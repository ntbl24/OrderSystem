package com.abug.fulfillment.infrastructure.web.dto;

import com.abug.fulfillment.domain.model.EventSource;
import com.abug.fulfillment.domain.model.FulfillmentOrderStatus;
import com.abug.fulfillment.domain.model.FulfillmentStatus;
import com.abug.fulfillment.domain.model.HoldReason;
import com.abug.fulfillment.domain.model.InventorySyncStatus;
import com.abug.fulfillment.domain.model.TrackingStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class FulfillmentDtos {

    private FulfillmentDtos() {
    }

    public record FulfillmentOrderSummaryResponse(
            UUID id,
            UUID orderId,
            String orderNumber,
            FulfillmentOrderStatus status,
            UUID locationId,
            String locationCodeSnapshot,
            String locationNameSnapshot,
            String shippingOptionCode,
            String shippingOptionName,
            long shippingFeeAllocated,
            String currencyCode,
            boolean orderCanceled,
            Instant eligibleAt,
            Instant createdAt,
            Instant updatedAt
    ) {
    }

    public record FulfillmentOrderItemResponse(
            UUID id,
            UUID orderItemId,
            UUID productId,
            UUID variantId,
            String sku,
            String productName,
            int quantityAllocated,
            int quantityFulfilled,
            int quantityRemaining,
            boolean requiresShipping
    ) {
    }

    public record FulfillmentHoldResponse(
            UUID id,
            HoldReason reason,
            String note,
            String createdBy,
            Instant releasedAt,
            String releasedBy,
            Instant createdAt
    ) {
    }

    public record AddressResponse(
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

    public record OriginAddressResponse(
            UUID locationId,
            String locationCode,
            String locationName,
            String province,
            String countryCode
    ) {
    }

    public record FulfillmentItemResponse(
            UUID id,
            UUID fulfillmentOrderItemId,
            UUID orderItemId,
            UUID variantId,
            String sku,
            String productName,
            int quantity
    ) {
    }

    public record FulfillmentEventResponse(
            UUID id,
            String eventType,
            TrackingStatus status,
            String description,
            String locationText,
            Instant happenedAt,
            EventSource source
    ) {
    }

    public record FulfillmentResponse(
            UUID id,
            UUID fulfillmentOrderId,
            UUID orderId,
            UUID locationId,
            String providerId,
            FulfillmentStatus status,
            String trackingNumber,
            String trackingUrl,
            String providerReference,
            InventorySyncStatus inventorySyncStatus,
            Instant packedAt,
            Instant shippedAt,
            Instant deliveredAt,
            Instant canceledAt,
            String cancelReason,
            List<FulfillmentItemResponse> items,
            List<FulfillmentEventResponse> events,
            Instant createdAt,
            Instant updatedAt
    ) {
    }

    public record FulfillmentOrderDetailResponse(
            UUID id,
            UUID orderId,
            String orderNumber,
            FulfillmentOrderStatus status,
            UUID locationId,
            String locationCodeSnapshot,
            String locationNameSnapshot,
            String shippingOptionCode,
            String shippingOptionName,
            long shippingFeeAllocated,
            String currencyCode,
            boolean orderCanceled,
            AddressResponse destinationAddress,
            OriginAddressResponse originAddress,
            List<FulfillmentOrderItemResponse> items,
            List<FulfillmentHoldResponse> holds,
            List<FulfillmentResponse> fulfillments,
            Instant eligibleAt,
            Instant canceledAt,
            Instant createdAt,
            Instant updatedAt
    ) {
    }

    public record StoreFulfillmentViewResponse(
            UUID fulfillmentId,
            UUID orderId,
            FulfillmentStatus status,
            String providerId,
            String trackingNumber,
            String trackingUrl,
            Instant packedAt,
            Instant shippedAt,
            Instant deliveredAt,
            List<FulfillmentItemResponse> items,
            List<FulfillmentEventResponse> events
    ) {
    }

    public record CreateHoldRequest(
            @NotNull HoldReason reason,
            @Size(max = 500) String note
    ) {
    }

    public record ReleaseHoldRequest(
            @Size(max = 500) String note
    ) {
    }

    public record CancelRequest(
            @Size(max = 255) String reason
    ) {
    }

    public record PackItemRequest(
            @NotNull UUID orderItemId,
            @Min(1) int quantity
    ) {
    }

    public record PackFulfillmentRequest(
            @NotEmpty @Valid List<PackItemRequest> items,
            @NotBlank @Size(max = 64) String providerId,
            @Size(max = 128) String trackingNumber,
            @Size(max = 500) String trackingUrl,
            String metadata
    ) {
    }

    public record UpdateTrackingRequest(
            @NotBlank @Size(max = 128) String trackingNumber,
            @Size(max = 500) String trackingUrl,
            @Size(max = 500) String note
    ) {
    }

    public record ShipFulfillmentRequest(
            @Size(max = 128) String trackingNumber,
            @Size(max = 500) String trackingUrl,
            @Size(max = 500) String note
    ) {
    }

    public record DeliveryOutcomeRequest(
            @Size(max = 500) String note,
            @Size(max = 255) String locationText
    ) {
    }
}

