package com.abug.fulfillment.application.port.out.provider;

import com.abug.fulfillment.domain.model.EventSource;
import com.abug.fulfillment.domain.model.TrackingStatus;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public interface FulfillmentProvider {

    String providerId();

    ProviderCapabilities capabilities();

    CreateShipmentResult createShipment(CreateShipmentCommand command);

    Optional<CreateShipmentResult> findByReference(String referenceId);

    CancelShipmentResult cancelShipment(CancelShipmentCommand command);

    List<TrackingEvent> retrieveTracking(TrackingQuery query);

    boolean verifyWebhook(WebhookRequest request);

    List<TrackingEvent> parseWebhook(WebhookRequest request);

    record ProviderCapabilities(
            boolean supportsRateCalculation,
            boolean supportsCreateShipment,
            boolean supportsCancelShipment,
            boolean supportsTracking,
            boolean supportsWebhook,
            boolean supportsLabelDocument
    ) {
    }

    record CreateShipmentCommand(
            UUID fulfillmentId,
            UUID fulfillmentOrderId,
            UUID orderId,
            UUID locationId,
            String providerReference,
            String trackingNumber,
            String trackingUrl,
            String metadata
    ) {
    }

    record CreateShipmentResult(
            boolean success,
            boolean ambiguousTimeout,
            String providerReference,
            String trackingNumber,
            String trackingUrl,
            String providerData,
            String errorMessage
    ) {
    }

    record CancelShipmentCommand(
            UUID fulfillmentId,
            String providerReference,
            String trackingNumber,
            String reason
    ) {
    }

    record CancelShipmentResult(
            boolean canceled,
            String errorMessage
    ) {
    }

    record TrackingQuery(
            UUID fulfillmentId,
            String providerReference,
            String trackingNumber
    ) {
    }

    record WebhookRequest(
            String providerId,
            String rawBody,
            Map<String, String> headers
    ) {
    }

    record TrackingEvent(
            String providerEventId,
            String eventType,
            TrackingStatus status,
            String description,
            String locationText,
            Instant happenedAt,
            EventSource source,
            String rawPayload
    ) {
    }
}

