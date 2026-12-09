package com.abug.fulfillment.application.usecase;

import com.abug.fulfillment.application.port.out.provider.FulfillmentProvider;
import com.abug.fulfillment.common.exception.AppException;
import com.abug.fulfillment.common.exception.ErrorCode;
import com.abug.fulfillment.common.util.PayloadHasher;
import com.abug.fulfillment.domain.model.EventSource;
import com.abug.fulfillment.domain.model.FulfillmentStatus;
import com.abug.fulfillment.domain.model.TrackingStatus;
import com.abug.fulfillment.infrastructure.messaging.OutboxEventWriter;
import com.abug.fulfillment.infrastructure.persistence.entity.FulfillmentEventEntity;
import com.abug.fulfillment.infrastructure.persistence.entity.FulfillmentItemEntity;
import com.abug.fulfillment.infrastructure.persistence.entity.FulfillmentShipmentEntity;
import com.abug.fulfillment.infrastructure.persistence.entity.WebhookReceiptEntity;
import com.abug.fulfillment.infrastructure.persistence.repository.FulfillmentEventJpaRepository;
import com.abug.fulfillment.infrastructure.persistence.repository.FulfillmentItemJpaRepository;
import com.abug.fulfillment.infrastructure.persistence.repository.FulfillmentShipmentJpaRepository;
import com.abug.fulfillment.infrastructure.persistence.repository.WebhookReceiptJpaRepository;
import com.abug.fulfillment.infrastructure.provider.FulfillmentProviderRegistry;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class WebhookService {

    private final FulfillmentProviderRegistry providerRegistry;
    private final WebhookReceiptJpaRepository receiptRepository;
    private final FulfillmentShipmentJpaRepository shipmentRepository;
    private final FulfillmentItemJpaRepository fulfillmentItemRepository;
    private final FulfillmentEventJpaRepository eventRepository;
    private final OutboxEventWriter outboxWriter;

    @Transactional
    public void handleWebhook(String providerId, String rawBody, Map<String, String> headers) {
        FulfillmentProvider provider = providerRegistry.getRequired(providerId);
        FulfillmentProvider.WebhookRequest request = new FulfillmentProvider.WebhookRequest(providerId, rawBody, headers);
        if (!provider.capabilities().supportsWebhook() || !provider.verifyWebhook(request)) {
            throw new AppException(ErrorCode.WEBHOOK_SIGNATURE_INVALID);
        }

        List<FulfillmentProvider.TrackingEvent> events = provider.parseWebhook(request);
        String payloadHash = PayloadHasher.sha256(rawBody);

        for (FulfillmentProvider.TrackingEvent event : events) {
            if (event.providerEventId() != null) {
                Optional<WebhookReceiptEntity> existing = receiptRepository
                        .findByProviderIdAndProviderEventId(providerId, event.providerEventId());
                if (existing.isPresent()) {
                    continue;
                }
                receiptRepository.save(WebhookReceiptEntity.create(
                        providerId, event.providerEventId(), payloadHash, "PROCESSED"));
            }
            applyTrackingEvent(providerId, event);
        }
    }

    private void applyTrackingEvent(String providerId, FulfillmentProvider.TrackingEvent event) {
        if (event.providerEventId() != null
                && eventRepository.existsByProviderIdAndProviderEventId(providerId, event.providerEventId())) {
            return;
        }
        // Locate by providerReference or trackingNumber if present in rawPayload/event
        // Concrete carrier adapters should include shipment reference in TrackingEvent or resolve before returning.
        log.info("Normalized webhook event provider={} eventId={} status={}",
                providerId, event.providerEventId(), event.status());
    }

    public void applyEventToShipment(FulfillmentShipmentEntity shipment, FulfillmentProvider.TrackingEvent event) {
        eventRepository.save(FulfillmentEventEntity.create(
                shipment.getId(),
                shipment.getProviderId(),
                event.eventType(),
                event.status(),
                event.description(),
                event.locationText(),
                event.happenedAt(),
                EventSource.WEBHOOK,
                event.providerEventId(),
                event.rawPayload()
        ));

        // Prevent backward transitions from terminal states
        if (shipment.getStatus() == FulfillmentStatus.DELIVERED || shipment.getStatus() == FulfillmentStatus.CANCELED) {
            return;
        }

        Instant happenedAt = event.happenedAt() != null ? event.happenedAt() : Instant.now();
        if (event.status() == TrackingStatus.DELIVERED) {
            shipment.setStatus(FulfillmentStatus.DELIVERED);
            shipment.setDeliveredAt(happenedAt);
            shipmentRepository.save(shipment);

            List<FulfillmentItemEntity> items = fulfillmentItemRepository.findByFulfillmentId(shipment.getId());
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("fulfillmentId", shipment.getId());
            payload.put("fulfillmentOrderId", shipment.getFulfillmentOrderId());
            payload.put("orderId", shipment.getOrderId());
            payload.put("locationId", shipment.getLocationId());
            payload.put("deliveredAt", happenedAt.toString());
            payload.put("items", items.stream()
                    .map(i -> Map.of("orderItemId", i.getOrderItemId(), "quantity", i.getQuantity()))
                    .toList());
            outboxWriter.enqueue("Fulfillment", shipment.getId().toString(), "fulfillment.delivered", null, payload);
        } else if (event.status() == TrackingStatus.DELIVERY_ATTEMPT_FAILED) {
            shipment.setStatus(FulfillmentStatus.DELIVERY_FAILED);
            shipmentRepository.save(shipment);

            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("fulfillmentId", shipment.getId());
            payload.put("orderId", shipment.getOrderId());
            payload.put("reason", event.description());
            payload.put("happenedAt", happenedAt.toString());
            outboxWriter.enqueue("Fulfillment", shipment.getId().toString(), "fulfillment.delivery_failed", null, payload);
        } else {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("fulfillmentId", shipment.getId());
            payload.put("orderId", shipment.getOrderId());
            payload.put("normalizedStatus", event.status().name());
            payload.put("happenedAt", happenedAt.toString());
            outboxWriter.enqueue("Fulfillment", shipment.getId().toString(), "fulfillment.tracking_updated", null, payload);
        }
    }
}

