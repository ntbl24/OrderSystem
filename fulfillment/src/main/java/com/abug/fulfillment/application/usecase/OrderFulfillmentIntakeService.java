package com.abug.fulfillment.application.usecase;

import com.abug.fulfillment.application.port.out.provider.FulfillmentProvider;
import com.abug.fulfillment.common.util.PayloadHasher;
import com.abug.fulfillment.common.util.PiiMasker;
import com.abug.fulfillment.domain.model.FulfillmentOrderStatus;
import com.abug.fulfillment.domain.model.FulfillmentStatus;
import com.abug.fulfillment.infrastructure.configuration.FulfillmentProperties;
import com.abug.fulfillment.infrastructure.messaging.OrderFulfillmentEvents.LocationSnapshot;
import com.abug.fulfillment.infrastructure.messaging.OrderFulfillmentEvents.OrderCanceledPayload;
import com.abug.fulfillment.infrastructure.messaging.OrderFulfillmentEvents.OrderFulfillmentEligiblePayload;
import com.abug.fulfillment.infrastructure.messaging.OrderFulfillmentEvents.OrderItemSnapshot;
import com.abug.fulfillment.infrastructure.messaging.OrderFulfillmentEvents.ReservationAllocationSnapshot;
import com.abug.fulfillment.infrastructure.messaging.OrderFulfillmentEvents.ShippingAddressSnapshot;
import com.abug.fulfillment.infrastructure.messaging.OrderFulfillmentEvents.ShippingMethodSnapshot;
import com.abug.fulfillment.infrastructure.messaging.OutboxEventWriter;
import com.abug.fulfillment.infrastructure.persistence.entity.FulfillmentAddressEntity;
import com.abug.fulfillment.infrastructure.persistence.entity.FulfillmentOrderEntity;
import com.abug.fulfillment.infrastructure.persistence.entity.FulfillmentOrderItemEntity;
import com.abug.fulfillment.infrastructure.persistence.entity.FulfillmentOrderItemReservationEntity;
import com.abug.fulfillment.infrastructure.persistence.entity.FulfillmentOriginAddressEntity;
import com.abug.fulfillment.infrastructure.persistence.entity.FulfillmentShipmentEntity;
import com.abug.fulfillment.infrastructure.persistence.entity.InboxEventEntity;
import com.abug.fulfillment.infrastructure.persistence.repository.FulfillmentAddressJpaRepository;
import com.abug.fulfillment.infrastructure.persistence.repository.FulfillmentOrderItemJpaRepository;
import com.abug.fulfillment.infrastructure.persistence.repository.FulfillmentOrderItemReservationJpaRepository;
import com.abug.fulfillment.infrastructure.persistence.repository.FulfillmentOrderJpaRepository;
import com.abug.fulfillment.infrastructure.persistence.repository.FulfillmentOriginAddressJpaRepository;
import com.abug.fulfillment.infrastructure.persistence.repository.FulfillmentShipmentJpaRepository;
import com.abug.fulfillment.infrastructure.persistence.repository.InboxEventJpaRepository;
import com.abug.fulfillment.infrastructure.provider.FulfillmentProviderRegistry;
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
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderFulfillmentIntakeService {

    private final InboxEventJpaRepository inboxRepository;
    private final FulfillmentOrderJpaRepository fulfillmentOrderRepository;
    private final FulfillmentOrderItemJpaRepository fulfillmentOrderItemRepository;
    private final FulfillmentOrderItemReservationJpaRepository reservationRepository;
    private final FulfillmentAddressJpaRepository addressRepository;
    private final FulfillmentOriginAddressJpaRepository originAddressRepository;
    private final FulfillmentShipmentJpaRepository shipmentRepository;
    private final FulfillmentProviderRegistry providerRegistry;
    private final OutboxEventWriter outboxWriter;
    private final FulfillmentProperties properties;
    private final ObjectMapper objectMapper;

    @Transactional
    public void acceptRawEvent(String rawMessage) {
        JsonNode root = objectMapper.readTree(rawMessage);
        String messageIdRaw = textOrNull(root, "messageId");
        if (messageIdRaw == null) {
            messageIdRaw = textOrNull(root, "event_id");
        }
        String eventType = textOrNull(root, "eventType");
        if (eventType == null) {
            eventType = textOrNull(root, "type");
        }
        String correlationId = textOrNull(root, "correlationId");
        JsonNode payloadNode = root.get("payload");
        if (messageIdRaw == null || eventType == null || payloadNode == null || !payloadNode.isObject()) {
            throw new IllegalArgumentException("Malformed order fulfillment event envelope");
        }

        UUID messageId = UUID.fromString(messageIdRaw);
        String payloadHash = PayloadHasher.sha256(rawMessage);

        Optional<InboxEventEntity> existing = inboxRepository.findById(messageId);
        if (existing.isPresent()) {
            if (!existing.get().getPayloadHash().equals(payloadHash)) {
                throw new IllegalArgumentException("Conflicting messageId: " + messageId);
            }
            log.debug("Duplicate order event ignored messageId={} type={}", messageId, eventType);
            return;
        }

        switch (eventType) {
            case "order.fulfillment_eligible", "OrderFulfillmentEligible" -> {
                OrderFulfillmentEligiblePayload payload = objectMapper.treeToValue(payloadNode, OrderFulfillmentEligiblePayload.class);
                handleOrderFulfillmentEligible(payload, correlationId);
            }
            case "order.canceled", "OrderCanceled" -> {
                OrderCanceledPayload payload = objectMapper.treeToValue(payloadNode, OrderCanceledPayload.class);
                handleOrderCanceled(payload, correlationId);
            }
            default -> throw new IllegalArgumentException("Unsupported order event type: " + eventType);
        }

        inboxRepository.save(InboxEventEntity.create(messageId, eventType, payloadHash));
    }

    @Transactional
    public void handleOrderFulfillmentEligible(OrderFulfillmentEligiblePayload payload, String correlationId) {
        if (payload.orderId() == null || payload.shippingAddress() == null
                || payload.items() == null || payload.items().isEmpty()
                || payload.reservationAllocations() == null || payload.reservationAllocations().isEmpty()) {
            throw new IllegalArgumentException("Invalid order.fulfillment_eligible payload");
        }

        Map<UUID, OrderItemSnapshot> itemsById = payload.items().stream()
                .collect(Collectors.toMap(OrderItemSnapshot::orderItemId, Function.identity()));

        Map<UUID, LocationSnapshot> locationsById = payload.locations() == null
                ? Map.of()
                : payload.locations().stream()
                        .collect(Collectors.toMap(LocationSnapshot::locationId, Function.identity(), (a, b) -> a));

        Map<UUID, List<ReservationAllocationSnapshot>> allocationsByLocation = payload.reservationAllocations().stream()
                .collect(Collectors.groupingBy(ReservationAllocationSnapshot::locationId, LinkedHashMap::new, Collectors.toList()));

        UUID defaultLocationId = properties.getDefaultLocationId();
        ShippingAddressSnapshot addr = payload.shippingAddress();
        ShippingMethodSnapshot method = payload.shippingMethod();

        int locationCount = allocationsByLocation.size();
        for (Map.Entry<UUID, List<ReservationAllocationSnapshot>> entry : allocationsByLocation.entrySet()) {
            UUID locationId = entry.getKey();
            if (defaultLocationId != null && !defaultLocationId.equals(locationId)) {
                throw new IllegalArgumentException(
                        "MVP only supports defaultLocationId=" + defaultLocationId + ", got locationId=" + locationId);
            }
            if (fulfillmentOrderRepository.findByOrderIdAndLocationId(payload.orderId(), locationId).isPresent()) {
                continue;
            }

            FulfillmentAddressEntity destAddr = addressRepository.save(FulfillmentAddressEntity.create(
                    addr.recipientName(),
                    addr.phone(),
                    addr.addressLine(),
                    addr.ward(),
                    addr.district(),
                    addr.province(),
                    addr.countryCode(),
                    addr.postalCode()
            ));

            LocationSnapshot locSnap = locationsById.get(locationId);
            String locCode = locSnap != null && locSnap.code() != null ? locSnap.code() : properties.getDefaultLocationCode();
            String locName = locSnap != null && locSnap.name() != null ? locSnap.name() : properties.getDefaultLocationName();
            FulfillmentOriginAddressEntity originAddr = originAddressRepository.save(FulfillmentOriginAddressEntity.create(
                    locationId,
                    locCode,
                    locName,
                    locSnap != null ? locSnap.contactName() : null,
                    locSnap != null ? locSnap.phone() : null,
                    locSnap != null ? locSnap.addressLine() : null,
                    locSnap != null ? locSnap.ward() : null,
                    locSnap != null ? locSnap.district() : null,
                    locSnap != null ? locSnap.province() : null,
                    locSnap != null ? locSnap.countryCode() : addr.countryCode(),
                    locSnap != null ? locSnap.postalCode() : null,
                    locSnap != null ? locSnap.snapshotVersion() : 1L
            ));

            long allocatedFee = (method != null && locationCount == 1) ? method.fee() : 0L;
            String currency = method != null && method.currencyCode() != null ? method.currencyCode() : "VND";

            FulfillmentOrderEntity fo = fulfillmentOrderRepository.save(FulfillmentOrderEntity.create(
                    payload.orderId(),
                    payload.orderNumber(),
                    payload.buyerId(),
                    FulfillmentOrderStatus.OPEN,
                    locationId,
                    locCode,
                    locName,
                    originAddr.getId(),
                    method != null ? method.shippingOptionId() : null,
                    method != null ? method.code() : null,
                    method != null ? method.name() : null,
                    allocatedFee,
                    currency,
                    destAddr.getId(),
                    payload.eligibleAt(),
                    method != null ? method.providerData() : null
            ));

            Map<UUID, List<ReservationAllocationSnapshot>> byOrderItem = entry.getValue().stream()
                    .collect(Collectors.groupingBy(ReservationAllocationSnapshot::orderItemId, LinkedHashMap::new, Collectors.toList()));

            for (Map.Entry<UUID, List<ReservationAllocationSnapshot>> itemEntry : byOrderItem.entrySet()) {
                OrderItemSnapshot itemSnap = itemsById.get(itemEntry.getKey());
                if (itemSnap == null) {
                    throw new IllegalArgumentException("Unknown orderItemId in allocation: " + itemEntry.getKey());
                }
                int allocatedQty = itemEntry.getValue().stream().mapToInt(ReservationAllocationSnapshot::quantity).sum();
                FulfillmentOrderItemEntity foItem = fulfillmentOrderItemRepository.save(FulfillmentOrderItemEntity.create(
                        fo.getId(),
                        itemSnap.orderItemId(),
                        itemSnap.productId(),
                        itemSnap.variantId(),
                        itemSnap.sku(),
                        itemSnap.productName(),
                        allocatedQty,
                        itemSnap.requiresShipping()
                ));
                for (ReservationAllocationSnapshot alloc : itemEntry.getValue()) {
                    reservationRepository.save(FulfillmentOrderItemReservationEntity.create(
                            foItem.getId(),
                            alloc.reservationId(),
                            alloc.inventoryItemId(),
                            locationId,
                            alloc.quantity()
                    ));
                }
            }

            Map<String, Object> outboxPayload = new LinkedHashMap<>();
            outboxPayload.put("fulfillmentOrderId", fo.getId());
            outboxPayload.put("orderId", fo.getOrderId());
            outboxPayload.put("locationId", fo.getLocationId());
            outboxPayload.put("status", fo.getStatus().name());
            outboxWriter.enqueue("FulfillmentOrder", fo.getId().toString(), "fulfillment_order.created", correlationId, outboxPayload);

            log.info("Created FulfillmentOrder id={} orderId={} locationId={} recipientPhone={}",
                    fo.getId(), fo.getOrderId(), fo.getLocationId(), PiiMasker.maskPhone(addr.phone()));
        }
    }

    @Transactional
    public void handleOrderCanceled(OrderCanceledPayload payload, String correlationId) {
        if (payload.orderId() == null) {
            throw new IllegalArgumentException("Missing orderId in order.canceled");
        }
        List<FulfillmentOrderEntity> orders = fulfillmentOrderRepository.lockAllByOrderId(payload.orderId());
        for (FulfillmentOrderEntity fo : orders) {
            if (fo.getStatus() == FulfillmentOrderStatus.CANCELED) {
                continue;
            }
            fo.setOrderCanceled(true);

            List<FulfillmentShipmentEntity> shipments = shipmentRepository.findByFulfillmentOrderIdOrderByCreatedAtAsc(fo.getId());
            boolean hasDispatched = shipments.stream().anyMatch(s ->
                    s.getStatus() == FulfillmentStatus.SHIPPED
                            || s.getStatus() == FulfillmentStatus.DELIVERED
                            || s.getStatus() == FulfillmentStatus.DELIVERY_FAILED);

            if (hasDispatched) {
                fulfillmentOrderRepository.save(fo);
                Map<String, Object> blockedPayload = new LinkedHashMap<>();
                blockedPayload.put("fulfillmentOrderId", fo.getId());
                blockedPayload.put("orderId", fo.getOrderId());
                blockedPayload.put("locationId", fo.getLocationId());
                blockedPayload.put("reason", "SHIPMENT_ALREADY_DISPATCHED");
                outboxWriter.enqueue("FulfillmentOrder", fo.getId().toString(),
                        "fulfillment_order.cancel_blocked", correlationId, blockedPayload);
                continue;
            }

            for (FulfillmentShipmentEntity shipment : shipments) {
                if (shipment.getStatus() == FulfillmentStatus.CREATING || shipment.getStatus() == FulfillmentStatus.PACKED) {
                    FulfillmentProvider provider = providerRegistry.getRequired(shipment.getProviderId());
                    provider.cancelShipment(new FulfillmentProvider.CancelShipmentCommand(
                            shipment.getId(), shipment.getProviderReference(), shipment.getTrackingNumber(), payload.reason()));
                    shipment.setStatus(FulfillmentStatus.CANCELED);
                    shipment.setCanceledAt(Instant.now());
                    shipment.setCancelReason(payload.reason() != null ? payload.reason() : "ORDER_CANCELED");
                    shipmentRepository.save(shipment);

                    Map<String, Object> fCanceled = new LinkedHashMap<>();
                    fCanceled.put("fulfillmentId", shipment.getId());
                    fCanceled.put("fulfillmentOrderId", fo.getId());
                    fCanceled.put("orderId", fo.getOrderId());
                    fCanceled.put("locationId", fo.getLocationId());
                    fCanceled.put("reason", shipment.getCancelReason());
                    outboxWriter.enqueue("Fulfillment", shipment.getId().toString(),
                            "fulfillment.canceled", correlationId, fCanceled);
                }
            }

            fo.setStatus(FulfillmentOrderStatus.CANCELED);
            fo.setCanceledAt(Instant.now());
            fulfillmentOrderRepository.save(fo);

            Map<String, Object> foCanceled = new LinkedHashMap<>();
            foCanceled.put("fulfillmentOrderId", fo.getId());
            foCanceled.put("orderId", fo.getOrderId());
            foCanceled.put("locationId", fo.getLocationId());
            foCanceled.put("reason", payload.reason() != null ? payload.reason() : "ORDER_CANCELED");
            outboxWriter.enqueue("FulfillmentOrder", fo.getId().toString(),
                    "fulfillment_order.canceled", correlationId, foCanceled);
        }
    }

    private String textOrNull(JsonNode node, String field) {
        JsonNode child = node.get(field);
        return (child != null && child.isString() && !child.asString().isBlank()) ? child.asString() : null;
    }
}

