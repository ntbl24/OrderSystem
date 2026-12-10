package com.abug.fulfillment.application.usecase;

import com.abug.fulfillment.application.port.out.InventoryGateway;
import com.abug.fulfillment.application.port.out.provider.FulfillmentProvider;
import com.abug.fulfillment.common.exception.AppException;
import com.abug.fulfillment.common.exception.ErrorCode;
import com.abug.fulfillment.common.util.PayloadHasher;
import com.abug.fulfillment.domain.model.EventSource;
import com.abug.fulfillment.domain.model.FulfillmentOrderStatus;
import com.abug.fulfillment.domain.model.FulfillmentStatus;
import com.abug.fulfillment.domain.model.InventorySyncStatus;
import com.abug.fulfillment.domain.model.TrackingStatus;
import com.abug.fulfillment.infrastructure.messaging.OutboxEventWriter;
import com.abug.fulfillment.infrastructure.persistence.entity.AuditLogEntity;
import com.abug.fulfillment.infrastructure.persistence.entity.FulfillmentEventEntity;
import com.abug.fulfillment.infrastructure.persistence.entity.FulfillmentItemEntity;
import com.abug.fulfillment.infrastructure.persistence.entity.FulfillmentOrderEntity;
import com.abug.fulfillment.infrastructure.persistence.entity.FulfillmentOrderItemEntity;
import com.abug.fulfillment.infrastructure.persistence.entity.FulfillmentOrderItemReservationEntity;
import com.abug.fulfillment.infrastructure.persistence.entity.FulfillmentShipmentEntity;
import com.abug.fulfillment.infrastructure.persistence.entity.IdempotencyKeyEntity;
import com.abug.fulfillment.infrastructure.persistence.repository.AuditLogJpaRepository;
import com.abug.fulfillment.infrastructure.persistence.repository.FulfillmentEventJpaRepository;
import com.abug.fulfillment.infrastructure.persistence.repository.FulfillmentHoldJpaRepository;
import com.abug.fulfillment.infrastructure.persistence.repository.FulfillmentItemJpaRepository;
import com.abug.fulfillment.infrastructure.persistence.repository.FulfillmentOrderItemJpaRepository;
import com.abug.fulfillment.infrastructure.persistence.repository.FulfillmentOrderItemReservationJpaRepository;
import com.abug.fulfillment.infrastructure.persistence.repository.FulfillmentOrderJpaRepository;
import com.abug.fulfillment.infrastructure.persistence.repository.FulfillmentShipmentJpaRepository;
import com.abug.fulfillment.infrastructure.persistence.repository.IdempotencyKeyJpaRepository;
import com.abug.fulfillment.infrastructure.provider.FulfillmentProviderRegistry;
import com.abug.fulfillment.infrastructure.security.SecurityContextCurrentActor;
import com.abug.fulfillment.infrastructure.web.dto.FulfillmentDtos.CancelRequest;
import com.abug.fulfillment.infrastructure.web.dto.FulfillmentDtos.DeliveryOutcomeRequest;
import com.abug.fulfillment.infrastructure.web.dto.FulfillmentDtos.FulfillmentResponse;
import com.abug.fulfillment.infrastructure.web.dto.FulfillmentDtos.PackFulfillmentRequest;
import com.abug.fulfillment.infrastructure.web.dto.FulfillmentDtos.PackItemRequest;
import com.abug.fulfillment.infrastructure.web.dto.FulfillmentDtos.ShipFulfillmentRequest;
import com.abug.fulfillment.infrastructure.web.dto.FulfillmentDtos.UpdateTrackingRequest;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;

@Slf4j
@Service
@RequiredArgsConstructor
public class FulfillmentLifecycleService {

    private final FulfillmentOrderJpaRepository fulfillmentOrderRepository;
    private final FulfillmentOrderItemJpaRepository orderItemRepository;
    private final FulfillmentOrderItemReservationJpaRepository reservationRepository;
    private final FulfillmentHoldJpaRepository holdRepository;
    private final FulfillmentShipmentJpaRepository shipmentRepository;
    private final FulfillmentItemJpaRepository fulfillmentItemRepository;
    private final FulfillmentEventJpaRepository eventRepository;
    private final IdempotencyKeyJpaRepository idempotencyRepository;
    private final AuditLogJpaRepository auditLogRepository;
    private final FulfillmentProviderRegistry providerRegistry;
    private final InventoryGateway inventoryGateway;
    private final OutboxEventWriter outboxWriter;
    private final FulfillmentOrderService fulfillmentOrderService;
    private final SecurityContextCurrentActor currentActor;
    private final TransactionTemplate transactionTemplate;
    private final ObjectMapper objectMapper;

    public FulfillmentResponse pack(UUID fulfillmentOrderId, PackFulfillmentRequest request, String idempotencyKey) {
        String operation = "PACK:" + fulfillmentOrderId;
        String payloadHash = PayloadHasher.sha256(objectMapper.writeValueAsString(request));
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            Optional<IdempotencyKeyEntity> existing = idempotencyRepository.findByOperationAndRequestKey(operation, idempotencyKey);
            if (existing.isPresent()) {
                if (!existing.get().getPayloadHash().equals(payloadHash)) {
                    throw new AppException(ErrorCode.IDEMPOTENCY_CONFLICT);
                }
                return objectMapper.readValue(existing.get().getResponseBody(), FulfillmentResponse.class);
            }
        }

        FulfillmentProvider provider = providerRegistry.getRequired(request.providerId());
        String actor = currentActor.currentActorId();

        // Phase 1 TX: lock FulfillmentOrder + items, validate, reserve local quantity, create CREATING shipment
        FulfillmentShipmentEntity creating = transactionTemplate.execute(status -> {
            FulfillmentOrderEntity fo = fulfillmentOrderRepository.lockById(fulfillmentOrderId)
                    .orElseThrow(() -> new AppException(ErrorCode.FULFILLMENT_ORDER_NOT_FOUND));
            if (!currentActor.canAccessLocation(fo.getLocationId().toString())) {
                throw new AppException(ErrorCode.UNAUTHORIZED);
            }
            if (fo.isOrderCanceled() || fo.getStatus() == FulfillmentOrderStatus.CANCELED
                    || fo.getStatus() == FulfillmentOrderStatus.COMPLETED) {
                throw new AppException(ErrorCode.FULFILLMENT_ORDER_NOT_FULFILLABLE);
            }
            if (fo.getStatus() == FulfillmentOrderStatus.ON_HOLD
                    || holdRepository.existsByFulfillmentOrderIdAndReleasedAtIsNull(fo.getId())) {
                throw new AppException(ErrorCode.FULFILLMENT_ORDER_ON_HOLD);
            }

            List<FulfillmentOrderItemEntity> foItems = orderItemRepository.lockByFulfillmentOrderId(fo.getId());
            Map<UUID, FulfillmentOrderItemEntity> byOrderItemId = foItems.stream()
                    .collect(Collectors.toMap(FulfillmentOrderItemEntity::getOrderItemId, Function.identity()));

            UUID fulfillmentId = UUID.randomUUID();
            String providerRef = "fulfillment:" + fulfillmentId;
            FulfillmentShipmentEntity shipment = shipmentRepository.save(FulfillmentShipmentEntity.createCreating(
                    fulfillmentId,
                    fo.getId(),
                    fo.getOrderId(),
                    fo.getLocationId(),
                    fo.getOriginAddressSnapshotId(),
                    provider.providerId(),
                    providerRef,
                    request.metadata()
            ));

            for (PackItemRequest reqItem : request.items()) {
                FulfillmentOrderItemEntity foItem = byOrderItemId.get(reqItem.orderItemId());
                if (foItem == null) {
                    throw new AppException(ErrorCode.INVALID_INPUT,
                            "Order item not allocated to this location: " + reqItem.orderItemId());
                }
                if (reqItem.quantity() > foItem.getQuantityRemaining()) {
                    throw new AppException(ErrorCode.QUANTITY_EXCEEDS_REMAINING);
                }
                foItem.setQuantityFulfilled(foItem.getQuantityFulfilled() + reqItem.quantity());
                orderItemRepository.save(foItem);

                fulfillmentItemRepository.save(FulfillmentItemEntity.create(
                        shipment.getId(),
                        foItem.getId(),
                        foItem.getOrderItemId(),
                        foItem.getVariantId(),
                        foItem.getSku(),
                        foItem.getProductName(),
                        reqItem.quantity()
                ));
            }

            fo.setStatus(FulfillmentOrderStatus.IN_PROGRESS);
            fulfillmentOrderRepository.save(fo);
            return shipment;
        });

        // External call outside DB transaction
        FulfillmentProvider.CreateShipmentResult providerResult;
        try {
            providerResult = provider.createShipment(new FulfillmentProvider.CreateShipmentCommand(
                    creating.getId(),
                    creating.getFulfillmentOrderId(),
                    creating.getOrderId(),
                    creating.getLocationId(),
                    creating.getProviderReference(),
                    request.trackingNumber(),
                    request.trackingUrl(),
                    request.metadata()
            ));
        } catch (Exception ex) {
            log.error("Provider createShipment failed for fulfillmentId={}: {}", creating.getId(), ex.getMessage());
            rollbackCreatingOnFailure(creating.getId(), "Provider error: " + ex.getMessage());
            throw new AppException(ErrorCode.PROVIDER_ERROR, ex.getMessage());
        }

        if (providerResult.ambiguousTimeout()) {
            log.warn("Provider createShipment timed out ambiguously for fulfillmentId={}, keeping CREATING for reconciliation",
                    creating.getId());
            return fulfillmentOrderService.toFulfillmentResponse(creating);
        }

        if (!providerResult.success()) {
            rollbackCreatingOnFailure(creating.getId(), providerResult.errorMessage());
            throw new AppException(ErrorCode.PROVIDER_ERROR, providerResult.errorMessage());
        }

        // Phase 2 TX: transition CREATING -> PACKED, emit fulfillment.created, store idempotency key
        FulfillmentResponse response = transactionTemplate.execute(status -> {
            FulfillmentShipmentEntity shipment = shipmentRepository.lockById(creating.getId())
                    .orElseThrow(() -> new AppException(ErrorCode.FULFILLMENT_NOT_FOUND));
            shipment.setStatus(FulfillmentStatus.PACKED);
            shipment.setPackedAt(Instant.now());
            shipment.setTrackingNumber(providerResult.trackingNumber());
            shipment.setTrackingUrl(providerResult.trackingUrl());
            shipment.setProviderData(providerResult.providerData());
            shipmentRepository.save(shipment);

            if (providerResult.trackingNumber() != null && !providerResult.trackingNumber().isBlank()) {
                eventRepository.save(FulfillmentEventEntity.create(
                        shipment.getId(),
                        shipment.getProviderId(),
                        "LABEL_CREATED",
                        TrackingStatus.LABEL_CREATED,
                        "Packed and label recorded",
                        null,
                        Instant.now(),
                        EventSource.MANUAL,
                        null,
                        null
                ));
            }

            auditLogRepository.save(AuditLogEntity.create(
                    actor, "PACK_FULFILLMENT", "Fulfillment", shipment.getId().toString(),
                    shipment.getLocationId(), "fulfillmentOrderId=" + shipment.getFulfillmentOrderId()));

            List<FulfillmentItemEntity> packedItems = fulfillmentItemRepository.findByFulfillmentId(shipment.getId());
            Map<String, Object> outboxPayload = new LinkedHashMap<>();
            outboxPayload.put("fulfillmentId", shipment.getId());
            outboxPayload.put("fulfillmentOrderId", shipment.getFulfillmentOrderId());
            outboxPayload.put("orderId", shipment.getOrderId());
            outboxPayload.put("locationId", shipment.getLocationId());
            outboxPayload.put("items", packedItems.stream()
                    .map(i -> Map.of("orderItemId", i.getOrderItemId(), "quantity", i.getQuantity()))
                    .toList());
            outboxWriter.enqueue("Fulfillment", shipment.getId().toString(), "fulfillment.created", null, outboxPayload);

            FulfillmentResponse resp = fulfillmentOrderService.toFulfillmentResponse(shipment);
            if (idempotencyKey != null && !idempotencyKey.isBlank()) {
                idempotencyRepository.save(IdempotencyKeyEntity.create(
                        operation, idempotencyKey, payloadHash, 201, objectMapper.writeValueAsString(resp)));
            }
            return resp;
        });

        return response;
    }

    public FulfillmentResponse updateTracking(UUID fulfillmentId, UpdateTrackingRequest request) {
        return transactionTemplate.execute(status -> {
            FulfillmentShipmentEntity shipment = shipmentRepository.lockById(fulfillmentId)
                    .orElseThrow(() -> new AppException(ErrorCode.FULFILLMENT_NOT_FOUND));
            if (!currentActor.canAccessLocation(shipment.getLocationId().toString())) {
                throw new AppException(ErrorCode.UNAUTHORIZED);
            }
            if (shipment.getStatus() == FulfillmentStatus.CANCELED || shipment.getStatus() == FulfillmentStatus.DELIVERED) {
                throw new AppException(ErrorCode.INVALID_STATE_TRANSITION,
                        "Cannot update tracking in status " + shipment.getStatus());
            }

            shipment.setTrackingNumber(request.trackingNumber().trim());
            shipment.setTrackingUrl(request.trackingUrl());
            shipmentRepository.save(shipment);

            TrackingStatus trackingStatus = shipment.getStatus() == FulfillmentStatus.PACKED
                    ? TrackingStatus.LABEL_CREATED
                    : TrackingStatus.IN_TRANSIT;
            Instant now = Instant.now();
            eventRepository.save(FulfillmentEventEntity.create(
                    shipment.getId(),
                    shipment.getProviderId(),
                    "TRACKING_UPDATED",
                    trackingStatus,
                    request.note() != null ? request.note() : "Manual tracking updated",
                    null,
                    now,
                    EventSource.MANUAL,
                    null,
                    null
            ));

            auditLogRepository.save(AuditLogEntity.create(
                    currentActor.currentActorId(), "UPDATE_TRACKING", "Fulfillment",
                    shipment.getId().toString(), shipment.getLocationId(),
                    "trackingNumber=" + shipment.getTrackingNumber()));

            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("fulfillmentId", shipment.getId());
            payload.put("orderId", shipment.getOrderId());
            payload.put("locationId", shipment.getLocationId());
            payload.put("trackingNumber", shipment.getTrackingNumber());
            payload.put("normalizedStatus", trackingStatus.name());
            payload.put("happenedAt", now.toString());
            outboxWriter.enqueue("Fulfillment", shipment.getId().toString(), "fulfillment.tracking_updated", null, payload);

            return fulfillmentOrderService.toFulfillmentResponse(shipment);
        });
    }

    public FulfillmentResponse ship(UUID fulfillmentId, ShipFulfillmentRequest request, String idempotencyKey) {
        String operation = "SHIP:" + fulfillmentId;
        String payloadHash = PayloadHasher.sha256(request == null ? "" : objectMapper.writeValueAsString(request));
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            Optional<IdempotencyKeyEntity> existing = idempotencyRepository.findByOperationAndRequestKey(operation, idempotencyKey);
            if (existing.isPresent()) {
                if (!existing.get().getPayloadHash().equals(payloadHash)) {
                    throw new AppException(ErrorCode.IDEMPOTENCY_CONFLICT);
                }
                return objectMapper.readValue(existing.get().getResponseBody(), FulfillmentResponse.class);
            }
        }

        // Phase 1 TX: durably persist SHIPPED handoff first; NEVER roll back to PACKED if Inventory fails
        FulfillmentShipmentEntity shipped = transactionTemplate.execute(status -> {
            FulfillmentShipmentEntity shipment = shipmentRepository.lockById(fulfillmentId)
                    .orElseThrow(() -> new AppException(ErrorCode.FULFILLMENT_NOT_FOUND));
            if (!currentActor.canAccessLocation(shipment.getLocationId().toString())) {
                throw new AppException(ErrorCode.UNAUTHORIZED);
            }
            if (shipment.getStatus() == FulfillmentStatus.SHIPPED || shipment.getStatus() == FulfillmentStatus.DELIVERED) {
                return shipment;
            }
            if (shipment.getStatus() != FulfillmentStatus.PACKED) {
                throw new AppException(ErrorCode.INVALID_STATE_TRANSITION,
                        "Fulfillment must be PACKED before ship, current=" + shipment.getStatus());
            }

            if (request != null) {
                if (request.trackingNumber() != null && !request.trackingNumber().isBlank()) {
                    shipment.setTrackingNumber(request.trackingNumber().trim());
                }
                if (request.trackingUrl() != null && !request.trackingUrl().isBlank()) {
                    shipment.setTrackingUrl(request.trackingUrl().trim());
                }
            }

            Instant now = Instant.now();
            shipment.setStatus(FulfillmentStatus.SHIPPED);
            shipment.setShippedAt(now);
            shipment.setInventorySyncStatus(InventorySyncStatus.PENDING);
            shipmentRepository.save(shipment);

            eventRepository.save(FulfillmentEventEntity.create(
                    shipment.getId(),
                    shipment.getProviderId(),
                    "HANDOFF_CONFIRMED",
                    TrackingStatus.PICKED_UP,
                    request != null && request.note() != null ? request.note() : "Handed over to carrier",
                    null,
                    now,
                    EventSource.MANUAL,
                    null,
                    null
            ));

            auditLogRepository.save(AuditLogEntity.create(
                    currentActor.currentActorId(), "SHIP_FULFILLMENT", "Fulfillment",
                    shipment.getId().toString(), shipment.getLocationId(),
                    "trackingNumber=" + shipment.getTrackingNumber()));

            List<FulfillmentItemEntity> items = fulfillmentItemRepository.findByFulfillmentId(shipment.getId());
            Map<String, Object> outboxPayload = new LinkedHashMap<>();
            outboxPayload.put("fulfillmentId", shipment.getId());
            outboxPayload.put("fulfillmentOrderId", shipment.getFulfillmentOrderId());
            outboxPayload.put("orderId", shipment.getOrderId());
            outboxPayload.put("locationId", shipment.getLocationId());
            outboxPayload.put("trackingNumber", shipment.getTrackingNumber());
            outboxPayload.put("trackingUrl", shipment.getTrackingUrl());
            outboxPayload.put("shippedAt", now.toString());
            outboxPayload.put("items", items.stream()
                    .map(i -> Map.of("orderItemId", i.getOrderItemId(), "quantity", i.getQuantity()))
                    .toList());
            outboxWriter.enqueue("Fulfillment", shipment.getId().toString(), "fulfillment.shipped", null, outboxPayload);

            // Check if parent FulfillmentOrder is now completely fulfilled
            FulfillmentOrderEntity fo = fulfillmentOrderRepository.lockById(shipment.getFulfillmentOrderId()).orElse(null);
            if (fo != null && fo.getStatus() == FulfillmentOrderStatus.IN_PROGRESS) {
                boolean anyRemaining = orderItemRepository.findByFulfillmentOrderId(fo.getId()).stream()
                        .anyMatch(i -> i.getQuantityRemaining() > 0);
                boolean anyUnshipped = shipmentRepository.findByFulfillmentOrderIdOrderByCreatedAtAsc(fo.getId()).stream()
                        .anyMatch(s -> s.getStatus() == FulfillmentStatus.CREATING || s.getStatus() == FulfillmentStatus.PACKED);
                if (!anyRemaining && !anyUnshipped) {
                    fo.setStatus(FulfillmentOrderStatus.COMPLETED);
                    fulfillmentOrderRepository.save(fo);
                }
            }

            return shipment;
        });

        // Phase 2: Consume Inventory reservations outside DB TX using stable idempotency key
        if (shipped.getInventorySyncStatus() != InventorySyncStatus.CONSUMED) {
            syncInventoryConsume(shipped.getId());
        }

        FulfillmentResponse finalResp = transactionTemplate.execute(status -> {
            FulfillmentShipmentEntity refreshed = shipmentRepository.findById(shipped.getId())
                    .orElseThrow(() -> new AppException(ErrorCode.FULFILLMENT_NOT_FOUND));
            FulfillmentResponse resp = fulfillmentOrderService.toFulfillmentResponse(refreshed);
            if (idempotencyKey != null && !idempotencyKey.isBlank()) {
                idempotencyRepository.findByOperationAndRequestKey(operation, idempotencyKey)
                        .orElseGet(() -> idempotencyRepository.save(IdempotencyKeyEntity.create(
                                operation, idempotencyKey, payloadHash, 200, objectMapper.writeValueAsString(resp))));
            }
            return resp;
        });

        return finalResp;
    }

    public boolean syncInventoryConsume(UUID fulfillmentId) {
        List<FulfillmentItemEntity> items = fulfillmentItemRepository.findByFulfillmentId(fulfillmentId);
        List<UUID> foItemIds = items.stream().map(FulfillmentItemEntity::getFulfillmentOrderItemId).distinct().toList();
        List<FulfillmentOrderItemReservationEntity> reservations = foItemIds.isEmpty()
                ? List.of()
                : reservationRepository.findByFulfillmentOrderItemIdIn(foItemIds);
        Map<UUID, List<FulfillmentOrderItemReservationEntity>> resByFoItem = reservations.stream()
                .collect(Collectors.groupingBy(FulfillmentOrderItemReservationEntity::getFulfillmentOrderItemId));

        boolean allSucceeded = true;
        for (FulfillmentItemEntity item : items) {
            List<FulfillmentOrderItemReservationEntity> itemReservations = resByFoItem.getOrDefault(item.getFulfillmentOrderItemId(), List.of());
            int remainingToConsume = item.getQuantity();
            for (FulfillmentOrderItemReservationEntity res : itemReservations) {
                if (remainingToConsume <= 0) {
                    break;
                }
                int qtyForRes = Math.min(remainingToConsume, res.getQuantity());
                String stableKey = "fulfillment:" + fulfillmentId + ":consume:" + res.getReservationId();
                try {
                    inventoryGateway.consumeReservation(
                            res.getReservationId(),
                            qtyForRes,
                            stableKey,
                            "Handoff fulfillment=" + fulfillmentId
                    );
                    remainingToConsume -= qtyForRes;
                } catch (Exception ex) {
                    log.warn("Inventory consume failed for fulfillmentId={} reservationId={}: {}",
                            fulfillmentId, res.getReservationId(), ex.getMessage());
                    allSucceeded = false;
                }
            }
        }

        final boolean consumed = allSucceeded;
        transactionTemplate.executeWithoutResult(status -> {
            shipmentRepository.lockById(fulfillmentId).ifPresent(shipment -> {
                if (consumed) {
                    shipment.setInventorySyncStatus(InventorySyncStatus.CONSUMED);
                    shipment.setInventoryConsumedAt(Instant.now());
                } else {
                    shipment.setInventorySyncStatus(InventorySyncStatus.FAILED);
                }
                shipmentRepository.save(shipment);
            });
        });

        return consumed;
    }

    public FulfillmentResponse deliver(UUID fulfillmentId, DeliveryOutcomeRequest request) {
        return transactionTemplate.execute(status -> {
            FulfillmentShipmentEntity shipment = shipmentRepository.lockById(fulfillmentId)
                    .orElseThrow(() -> new AppException(ErrorCode.FULFILLMENT_NOT_FOUND));
            if (!currentActor.canAccessLocation(shipment.getLocationId().toString())) {
                throw new AppException(ErrorCode.UNAUTHORIZED);
            }
            if (shipment.getStatus() == FulfillmentStatus.DELIVERED) {
                return fulfillmentOrderService.toFulfillmentResponse(shipment);
            }
            if (shipment.getStatus() != FulfillmentStatus.SHIPPED
                    && shipment.getStatus() != FulfillmentStatus.DELIVERY_FAILED) {
                throw new AppException(ErrorCode.INVALID_STATE_TRANSITION,
                        "Cannot mark delivered from status " + shipment.getStatus());
            }

            Instant now = Instant.now();
            shipment.setStatus(FulfillmentStatus.DELIVERED);
            shipment.setDeliveredAt(now);
            shipmentRepository.save(shipment);

            eventRepository.save(FulfillmentEventEntity.create(
                    shipment.getId(),
                    shipment.getProviderId(),
                    "DELIVERED",
                    TrackingStatus.DELIVERED,
                    request != null && request.note() != null ? request.note() : "Delivered to recipient",
                    request != null ? request.locationText() : null,
                    now,
                    EventSource.MANUAL,
                    null,
                    null
            ));

            auditLogRepository.save(AuditLogEntity.create(
                    currentActor.currentActorId(), "MARK_DELIVERED", "Fulfillment",
                    shipment.getId().toString(), shipment.getLocationId(), null));

            List<FulfillmentItemEntity> items = fulfillmentItemRepository.findByFulfillmentId(shipment.getId());
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("fulfillmentId", shipment.getId());
            payload.put("fulfillmentOrderId", shipment.getFulfillmentOrderId());
            payload.put("orderId", shipment.getOrderId());
            payload.put("locationId", shipment.getLocationId());
            payload.put("deliveredAt", now.toString());
            payload.put("items", items.stream()
                    .map(i -> Map.of("orderItemId", i.getOrderItemId(), "quantity", i.getQuantity()))
                    .toList());
            outboxWriter.enqueue("Fulfillment", shipment.getId().toString(), "fulfillment.delivered", null, payload);

            return fulfillmentOrderService.toFulfillmentResponse(shipment);
        });
    }

    public FulfillmentResponse markDeliveryFailed(UUID fulfillmentId, DeliveryOutcomeRequest request) {
        return transactionTemplate.execute(status -> {
            FulfillmentShipmentEntity shipment = shipmentRepository.lockById(fulfillmentId)
                    .orElseThrow(() -> new AppException(ErrorCode.FULFILLMENT_NOT_FOUND));
            if (!currentActor.canAccessLocation(shipment.getLocationId().toString())) {
                throw new AppException(ErrorCode.UNAUTHORIZED);
            }
            if (shipment.getStatus() != FulfillmentStatus.SHIPPED) {
                throw new AppException(ErrorCode.INVALID_STATE_TRANSITION,
                        "Cannot mark delivery failed from status " + shipment.getStatus());
            }

            Instant now = Instant.now();
            shipment.setStatus(FulfillmentStatus.DELIVERY_FAILED);
            shipmentRepository.save(shipment);

            String note = request != null && request.note() != null ? request.note() : "Delivery attempt failed";
            eventRepository.save(FulfillmentEventEntity.create(
                    shipment.getId(),
                    shipment.getProviderId(),
                    "DELIVERY_ATTEMPT_FAILED",
                    TrackingStatus.DELIVERY_ATTEMPT_FAILED,
                    note,
                    request != null ? request.locationText() : null,
                    now,
                    EventSource.MANUAL,
                    null,
                    null
            ));

            auditLogRepository.save(AuditLogEntity.create(
                    currentActor.currentActorId(), "MARK_DELIVERY_FAILED", "Fulfillment",
                    shipment.getId().toString(), shipment.getLocationId(), note));

            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("fulfillmentId", shipment.getId());
            payload.put("orderId", shipment.getOrderId());
            payload.put("locationId", shipment.getLocationId());
            payload.put("reason", note);
            payload.put("happenedAt", now.toString());
            outboxWriter.enqueue("Fulfillment", shipment.getId().toString(), "fulfillment.delivery_failed", null, payload);

            return fulfillmentOrderService.toFulfillmentResponse(shipment);
        });
    }

    public FulfillmentResponse cancelFulfillment(UUID fulfillmentId, CancelRequest request) {
        FulfillmentShipmentEntity preCheck = shipmentRepository.findById(fulfillmentId)
                .orElseThrow(() -> new AppException(ErrorCode.FULFILLMENT_NOT_FOUND));
        if (!currentActor.canAccessLocation(preCheck.getLocationId().toString())) {
            throw new AppException(ErrorCode.UNAUTHORIZED);
        }
        if (preCheck.getStatus() == FulfillmentStatus.CANCELED) {
            return fulfillmentOrderService.toFulfillmentResponse(preCheck);
        }
        if (preCheck.getStatus() == FulfillmentStatus.SHIPPED
                || preCheck.getStatus() == FulfillmentStatus.DELIVERED
                || preCheck.getStatus() == FulfillmentStatus.DELIVERY_FAILED) {
            throw new AppException(ErrorCode.FULFILLMENT_ALREADY_SHIPPED);
        }

        String reason = request != null && request.reason() != null ? request.reason() : "CANCELED_BEFORE_HANDOFF";
        FulfillmentProvider provider = providerRegistry.getRequired(preCheck.getProviderId());
        FulfillmentProvider.CancelShipmentResult cancelRes = provider.cancelShipment(
                new FulfillmentProvider.CancelShipmentCommand(
                        preCheck.getId(), preCheck.getProviderReference(), preCheck.getTrackingNumber(), reason));
        if (!cancelRes.canceled()) {
            throw new AppException(ErrorCode.PROVIDER_ERROR, cancelRes.errorMessage());
        }

        return transactionTemplate.execute(status -> {
            FulfillmentShipmentEntity shipment = shipmentRepository.lockById(fulfillmentId)
                    .orElseThrow(() -> new AppException(ErrorCode.FULFILLMENT_NOT_FOUND));
            if (shipment.getStatus() == FulfillmentStatus.CANCELED) {
                return fulfillmentOrderService.toFulfillmentResponse(shipment);
            }
            if (shipment.getStatus() == FulfillmentStatus.SHIPPED
                    || shipment.getStatus() == FulfillmentStatus.DELIVERED
                    || shipment.getStatus() == FulfillmentStatus.DELIVERY_FAILED) {
                throw new AppException(ErrorCode.FULFILLMENT_ALREADY_SHIPPED);
            }

            shipment.setStatus(FulfillmentStatus.CANCELED);
            shipment.setCanceledAt(Instant.now());
            shipment.setCancelReason(reason);
            shipmentRepository.save(shipment);

            FulfillmentOrderEntity fo = fulfillmentOrderRepository.lockById(shipment.getFulfillmentOrderId()).orElse(null);
            List<FulfillmentItemEntity> packedItems = fulfillmentItemRepository.findByFulfillmentId(shipment.getId());
            if (fo != null) {
                List<FulfillmentOrderItemEntity> foItems = orderItemRepository.lockByFulfillmentOrderId(fo.getId());
                Map<UUID, FulfillmentOrderItemEntity> byId = foItems.stream()
                        .collect(Collectors.toMap(FulfillmentOrderItemEntity::getId, Function.identity()));
                for (FulfillmentItemEntity item : packedItems) {
                    FulfillmentOrderItemEntity foItem = byId.get(item.getFulfillmentOrderItemId());
                    if (foItem != null) {
                        foItem.setQuantityFulfilled(Math.max(0, foItem.getQuantityFulfilled() - item.getQuantity()));
                        orderItemRepository.save(foItem);
                    }
                }
                if (fo.getStatus() == FulfillmentOrderStatus.IN_PROGRESS) {
                    boolean anyFulfilled = foItems.stream().anyMatch(i -> i.getQuantityFulfilled() > 0);
                    if (!anyFulfilled) {
                        fo.setStatus(FulfillmentOrderStatus.OPEN);
                        fulfillmentOrderRepository.save(fo);
                    }
                }
            }

            auditLogRepository.save(AuditLogEntity.create(
                    currentActor.currentActorId(), "CANCEL_FULFILLMENT", "Fulfillment",
                    shipment.getId().toString(), shipment.getLocationId(), reason));

            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("fulfillmentId", shipment.getId());
            payload.put("fulfillmentOrderId", shipment.getFulfillmentOrderId());
            payload.put("orderId", shipment.getOrderId());
            payload.put("locationId", shipment.getLocationId());
            payload.put("reason", reason);
            payload.put("items", packedItems.stream()
                    .map(i -> Map.of("orderItemId", i.getOrderItemId(), "quantity", i.getQuantity()))
                    .toList());
            outboxWriter.enqueue("Fulfillment", shipment.getId().toString(), "fulfillment.canceled", null, payload);

            return fulfillmentOrderService.toFulfillmentResponse(shipment);
        });
    }

    private void rollbackCreatingOnFailure(UUID fulfillmentId, String reason) {
        transactionTemplate.executeWithoutResult(status -> {
            FulfillmentShipmentEntity shipment = shipmentRepository.lockById(fulfillmentId).orElse(null);
            if (shipment == null || shipment.getStatus() != FulfillmentStatus.CREATING) {
                return;
            }
            shipment.setStatus(FulfillmentStatus.CANCELED);
            shipment.setCanceledAt(Instant.now());
            shipment.setCancelReason(reason);
            shipmentRepository.save(shipment);

            FulfillmentOrderEntity fo = fulfillmentOrderRepository.lockById(shipment.getFulfillmentOrderId()).orElse(null);
            if (fo != null) {
                List<FulfillmentOrderItemEntity> foItems = orderItemRepository.lockByFulfillmentOrderId(fo.getId());
                Map<UUID, FulfillmentOrderItemEntity> byId = foItems.stream()
                        .collect(Collectors.toMap(FulfillmentOrderItemEntity::getId, Function.identity()));
                for (FulfillmentItemEntity item : fulfillmentItemRepository.findByFulfillmentId(shipment.getId())) {
                    FulfillmentOrderItemEntity foItem = byId.get(item.getFulfillmentOrderItemId());
                    if (foItem != null) {
                        foItem.setQuantityFulfilled(Math.max(0, foItem.getQuantityFulfilled() - item.getQuantity()));
                        orderItemRepository.save(foItem);
                    }
                }
                if (fo.getStatus() == FulfillmentOrderStatus.IN_PROGRESS
                        && foItems.stream().noneMatch(i -> i.getQuantityFulfilled() > 0)) {
                    fo.setStatus(FulfillmentOrderStatus.OPEN);
                    fulfillmentOrderRepository.save(fo);
                }
            }
        });
    }
}

