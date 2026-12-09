package com.abug.fulfillment.application.usecase;

import com.abug.fulfillment.application.port.out.provider.FulfillmentProvider;
import com.abug.fulfillment.common.exception.AppException;
import com.abug.fulfillment.common.exception.ErrorCode;
import com.abug.fulfillment.domain.model.FulfillmentOrderStatus;
import com.abug.fulfillment.domain.model.FulfillmentStatus;
import com.abug.fulfillment.infrastructure.messaging.OutboxEventWriter;
import com.abug.fulfillment.infrastructure.persistence.entity.AuditLogEntity;
import com.abug.fulfillment.infrastructure.persistence.entity.FulfillmentAddressEntity;
import com.abug.fulfillment.infrastructure.persistence.entity.FulfillmentEventEntity;
import com.abug.fulfillment.infrastructure.persistence.entity.FulfillmentHoldEntity;
import com.abug.fulfillment.infrastructure.persistence.entity.FulfillmentItemEntity;
import com.abug.fulfillment.infrastructure.persistence.entity.FulfillmentOrderEntity;
import com.abug.fulfillment.infrastructure.persistence.entity.FulfillmentOrderItemEntity;
import com.abug.fulfillment.infrastructure.persistence.entity.FulfillmentOriginAddressEntity;
import com.abug.fulfillment.infrastructure.persistence.entity.FulfillmentShipmentEntity;
import com.abug.fulfillment.infrastructure.persistence.repository.AuditLogJpaRepository;
import com.abug.fulfillment.infrastructure.persistence.repository.FulfillmentAddressJpaRepository;
import com.abug.fulfillment.infrastructure.persistence.repository.FulfillmentEventJpaRepository;
import com.abug.fulfillment.infrastructure.persistence.repository.FulfillmentHoldJpaRepository;
import com.abug.fulfillment.infrastructure.persistence.repository.FulfillmentItemJpaRepository;
import com.abug.fulfillment.infrastructure.persistence.repository.FulfillmentOrderItemJpaRepository;
import com.abug.fulfillment.infrastructure.persistence.repository.FulfillmentOrderJpaRepository;
import com.abug.fulfillment.infrastructure.persistence.repository.FulfillmentOriginAddressJpaRepository;
import com.abug.fulfillment.infrastructure.persistence.repository.FulfillmentShipmentJpaRepository;
import com.abug.fulfillment.infrastructure.provider.FulfillmentProviderRegistry;
import com.abug.fulfillment.infrastructure.security.SecurityContextCurrentActor;
import com.abug.fulfillment.infrastructure.web.dto.FulfillmentDtos.AddressResponse;
import com.abug.fulfillment.infrastructure.web.dto.FulfillmentDtos.CancelRequest;
import com.abug.fulfillment.infrastructure.web.dto.FulfillmentDtos.CreateHoldRequest;
import com.abug.fulfillment.infrastructure.web.dto.FulfillmentDtos.FulfillmentEventResponse;
import com.abug.fulfillment.infrastructure.web.dto.FulfillmentDtos.FulfillmentHoldResponse;
import com.abug.fulfillment.infrastructure.web.dto.FulfillmentDtos.FulfillmentItemResponse;
import com.abug.fulfillment.infrastructure.web.dto.FulfillmentDtos.FulfillmentOrderDetailResponse;
import com.abug.fulfillment.infrastructure.web.dto.FulfillmentDtos.FulfillmentOrderItemResponse;
import com.abug.fulfillment.infrastructure.web.dto.FulfillmentDtos.FulfillmentOrderSummaryResponse;
import com.abug.fulfillment.infrastructure.web.dto.FulfillmentDtos.FulfillmentResponse;
import com.abug.fulfillment.infrastructure.web.dto.FulfillmentDtos.OriginAddressResponse;
import com.abug.fulfillment.infrastructure.web.dto.FulfillmentDtos.ReleaseHoldRequest;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class FulfillmentOrderService {

    private final FulfillmentOrderJpaRepository fulfillmentOrderRepository;
    private final FulfillmentOrderItemJpaRepository itemRepository;
    private final FulfillmentAddressJpaRepository addressRepository;
    private final FulfillmentOriginAddressJpaRepository originAddressRepository;
    private final FulfillmentHoldJpaRepository holdRepository;
    private final FulfillmentShipmentJpaRepository shipmentRepository;
    private final FulfillmentItemJpaRepository fulfillmentItemRepository;
    private final FulfillmentEventJpaRepository eventRepository;
    private final AuditLogJpaRepository auditLogRepository;
    private final FulfillmentProviderRegistry providerRegistry;
    private final OutboxEventWriter outboxWriter;
    private final SecurityContextCurrentActor currentActor;

    @Transactional(readOnly = true)
    public Page<FulfillmentOrderSummaryResponse> list(
            FulfillmentOrderStatus status,
            UUID locationId,
            Pageable pageable) {
        if (locationId != null && !currentActor.canAccessLocation(locationId.toString())) {
            throw new AppException(ErrorCode.UNAUTHORIZED);
        }
        return fulfillmentOrderRepository.search(status, locationId, pageable)
                .map(this::toSummaryResponse);
    }

    @Transactional(readOnly = true)
    public FulfillmentOrderDetailResponse getDetail(UUID id) {
        FulfillmentOrderEntity fo = fulfillmentOrderRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.FULFILLMENT_ORDER_NOT_FOUND));
        if (!currentActor.canAccessLocation(fo.getLocationId().toString())) {
            throw new AppException(ErrorCode.UNAUTHORIZED);
        }
        return buildDetailResponse(fo);
    }

    @Transactional
    public FulfillmentHoldResponse createHold(UUID fulfillmentOrderId, CreateHoldRequest request) {
        FulfillmentOrderEntity fo = fulfillmentOrderRepository.lockById(fulfillmentOrderId)
                .orElseThrow(() -> new AppException(ErrorCode.FULFILLMENT_ORDER_NOT_FOUND));
        if (!currentActor.canAccessLocation(fo.getLocationId().toString())) {
            throw new AppException(ErrorCode.UNAUTHORIZED);
        }
        if (fo.getStatus() == FulfillmentOrderStatus.COMPLETED || fo.getStatus() == FulfillmentOrderStatus.CANCELED) {
            throw new AppException(ErrorCode.INVALID_STATE_TRANSITION,
                    "Cannot hold fulfillment order in status " + fo.getStatus());
        }

        String actor = currentActor.currentActorId();
        FulfillmentHoldEntity hold = holdRepository.save(
                FulfillmentHoldEntity.create(fo.getId(), request.reason(), request.note(), actor));

        fo.setStatus(FulfillmentOrderStatus.ON_HOLD);
        fulfillmentOrderRepository.save(fo);

        auditLogRepository.save(AuditLogEntity.create(
                actor, "CREATE_HOLD", "FulfillmentOrder", fo.getId().toString(),
                fo.getLocationId(), "reason=" + request.reason()));

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("fulfillmentOrderId", fo.getId());
        payload.put("orderId", fo.getOrderId());
        payload.put("locationId", fo.getLocationId());
        payload.put("reason", request.reason().name());
        outboxWriter.enqueue("FulfillmentOrder", fo.getId().toString(), "fulfillment_order.held", null, payload);

        return toHoldResponse(hold);
    }

    @Transactional
    public FulfillmentHoldResponse releaseHold(UUID fulfillmentOrderId, UUID holdId, ReleaseHoldRequest request) {
        FulfillmentOrderEntity fo = fulfillmentOrderRepository.lockById(fulfillmentOrderId)
                .orElseThrow(() -> new AppException(ErrorCode.FULFILLMENT_ORDER_NOT_FOUND));
        if (!currentActor.canAccessLocation(fo.getLocationId().toString())) {
            throw new AppException(ErrorCode.UNAUTHORIZED);
        }
        FulfillmentHoldEntity hold = holdRepository.findByIdAndFulfillmentOrderId(holdId, fulfillmentOrderId)
                .orElseThrow(() -> new AppException(ErrorCode.HOLD_NOT_FOUND));
        if (!hold.isActive()) {
            return toHoldResponse(hold);
        }

        String actor = currentActor.currentActorId();
        hold.setReleasedAt(Instant.now());
        hold.setReleasedBy(actor);
        if (request != null && request.note() != null && !request.note().isBlank()) {
            hold.setNote((hold.getNote() != null ? hold.getNote() + " | " : "") + "Release: " + request.note());
        }
        holdRepository.save(hold);

        if (!holdRepository.existsByFulfillmentOrderIdAndReleasedAtIsNull(fo.getId())
                && fo.getStatus() == FulfillmentOrderStatus.ON_HOLD) {
            boolean anyFulfilled = itemRepository.findByFulfillmentOrderId(fo.getId()).stream()
                    .anyMatch(i -> i.getQuantityFulfilled() > 0);
            fo.setStatus(anyFulfilled ? FulfillmentOrderStatus.IN_PROGRESS : FulfillmentOrderStatus.OPEN);
            fulfillmentOrderRepository.save(fo);
        }

        auditLogRepository.save(AuditLogEntity.create(
                actor, "RELEASE_HOLD", "FulfillmentOrder", fo.getId().toString(),
                fo.getLocationId(), "holdId=" + holdId));

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("fulfillmentOrderId", fo.getId());
        payload.put("orderId", fo.getOrderId());
        payload.put("locationId", fo.getLocationId());
        outboxWriter.enqueue("FulfillmentOrder", fo.getId().toString(), "fulfillment_order.released", null, payload);

        return toHoldResponse(hold);
    }

    @Transactional
    public FulfillmentOrderDetailResponse cancelFulfillmentOrder(UUID fulfillmentOrderId, CancelRequest request) {
        FulfillmentOrderEntity fo = fulfillmentOrderRepository.lockById(fulfillmentOrderId)
                .orElseThrow(() -> new AppException(ErrorCode.FULFILLMENT_ORDER_NOT_FOUND));
        if (!currentActor.canAccessLocation(fo.getLocationId().toString())) {
            throw new AppException(ErrorCode.UNAUTHORIZED);
        }
        if (fo.getStatus() == FulfillmentOrderStatus.CANCELED) {
            return buildDetailResponse(fo);
        }
        if (fo.getStatus() == FulfillmentOrderStatus.COMPLETED) {
            throw new AppException(ErrorCode.INVALID_STATE_TRANSITION, "Completed fulfillment order cannot be canceled");
        }

        List<FulfillmentShipmentEntity> shipments = shipmentRepository.findByFulfillmentOrderIdOrderByCreatedAtAsc(fo.getId());
        boolean hasDispatched = shipments.stream().anyMatch(s ->
                s.getStatus() == FulfillmentStatus.SHIPPED
                        || s.getStatus() == FulfillmentStatus.DELIVERED
                        || s.getStatus() == FulfillmentStatus.DELIVERY_FAILED);
        if (hasDispatched) {
            throw new AppException(ErrorCode.FULFILLMENT_ALREADY_SHIPPED,
                    "Cannot cancel fulfillment order with dispatched shipments");
        }

        String reason = request != null && request.reason() != null ? request.reason() : "ADMIN_CANCELED";
        for (FulfillmentShipmentEntity shipment : shipments) {
            if (shipment.getStatus() == FulfillmentStatus.CREATING || shipment.getStatus() == FulfillmentStatus.PACKED) {
                FulfillmentProvider provider = providerRegistry.getRequired(shipment.getProviderId());
                provider.cancelShipment(new FulfillmentProvider.CancelShipmentCommand(
                        shipment.getId(), shipment.getProviderReference(), shipment.getTrackingNumber(), reason));
                shipment.setStatus(FulfillmentStatus.CANCELED);
                shipment.setCanceledAt(Instant.now());
                shipment.setCancelReason(reason);
                shipmentRepository.save(shipment);
            }
        }

        fo.setStatus(FulfillmentOrderStatus.CANCELED);
        fo.setCanceledAt(Instant.now());
        fulfillmentOrderRepository.save(fo);

        auditLogRepository.save(AuditLogEntity.create(
                currentActor.currentActorId(), "CANCEL_FULFILLMENT_ORDER", "FulfillmentOrder",
                fo.getId().toString(), fo.getLocationId(), reason));

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("fulfillmentOrderId", fo.getId());
        payload.put("orderId", fo.getOrderId());
        payload.put("locationId", fo.getLocationId());
        payload.put("reason", reason);
        outboxWriter.enqueue("FulfillmentOrder", fo.getId().toString(), "fulfillment_order.canceled", null, payload);

        return buildDetailResponse(fo);
    }

    public FulfillmentOrderDetailResponse buildDetailResponse(FulfillmentOrderEntity fo) {
        FulfillmentAddressEntity dest = addressRepository.findById(fo.getDestinationAddressId()).orElse(null);
        FulfillmentOriginAddressEntity origin = originAddressRepository.findById(fo.getOriginAddressSnapshotId()).orElse(null);
        List<FulfillmentOrderItemResponse> items = itemRepository.findByFulfillmentOrderId(fo.getId()).stream()
                .map(i -> new FulfillmentOrderItemResponse(
                        i.getId(), i.getOrderItemId(), i.getProductId(), i.getVariantId(),
                        i.getSku(), i.getProductName(), i.getQuantityAllocated(),
                        i.getQuantityFulfilled(), i.getQuantityRemaining(), i.isRequiresShipping()))
                .toList();
        List<FulfillmentHoldResponse> holds = holdRepository.findByFulfillmentOrderIdOrderByCreatedAtDesc(fo.getId()).stream()
                .map(this::toHoldResponse)
                .toList();
        List<FulfillmentResponse> fulfillments = shipmentRepository.findByFulfillmentOrderIdOrderByCreatedAtAsc(fo.getId())
                .stream()
                .map(this::toFulfillmentResponse)
                .toList();

        return new FulfillmentOrderDetailResponse(
                fo.getId(), fo.getOrderId(), fo.getOrderNumber(), fo.getStatus(),
                fo.getLocationId(), fo.getLocationCodeSnapshot(), fo.getLocationNameSnapshot(),
                fo.getShippingOptionCode(), fo.getShippingOptionName(), fo.getShippingFeeAllocated(),
                fo.getCurrencyCode(), fo.isOrderCanceled(),
                dest != null ? new AddressResponse(dest.getRecipientName(), dest.getPhone(), dest.getAddressLine(),
                        dest.getWard(), dest.getDistrict(), dest.getProvince(), dest.getCountryCode(), dest.getPostalCode()) : null,
                origin != null ? new OriginAddressResponse(origin.getLocationId(), origin.getLocationCode(),
                        origin.getLocationName(), origin.getProvince(), origin.getCountryCode()) : null,
                items, holds, fulfillments,
                fo.getEligibleAt(), fo.getCanceledAt(), fo.getCreatedAt(), fo.getUpdatedAt()
        );
    }

    public FulfillmentResponse toFulfillmentResponse(FulfillmentShipmentEntity f) {
        List<FulfillmentItemResponse> items = fulfillmentItemRepository.findByFulfillmentId(f.getId()).stream()
                .map(i -> new FulfillmentItemResponse(
                        i.getId(), i.getFulfillmentOrderItemId(), i.getOrderItemId(),
                        i.getVariantId(), i.getSku(), i.getProductName(), i.getQuantity()))
                .toList();
        List<FulfillmentEventResponse> events = eventRepository.findByFulfillmentIdOrderByHappenedAtAsc(f.getId()).stream()
                .map(e -> new FulfillmentEventResponse(
                        e.getId(), e.getEventType(), e.getStatus(), e.getDescription(),
                        e.getLocationText(), e.getHappenedAt(), e.getSource()))
                .toList();
        return new FulfillmentResponse(
                f.getId(), f.getFulfillmentOrderId(), f.getOrderId(), f.getLocationId(),
                f.getProviderId(), f.getStatus(), f.getTrackingNumber(), f.getTrackingUrl(),
                f.getProviderReference(), f.getInventorySyncStatus(),
                f.getPackedAt(), f.getShippedAt(), f.getDeliveredAt(), f.getCanceledAt(),
                f.getCancelReason(), items, events, f.getCreatedAt(), f.getUpdatedAt());
    }

    private FulfillmentOrderSummaryResponse toSummaryResponse(FulfillmentOrderEntity fo) {
        return new FulfillmentOrderSummaryResponse(
                fo.getId(), fo.getOrderId(), fo.getOrderNumber(), fo.getStatus(),
                fo.getLocationId(), fo.getLocationCodeSnapshot(), fo.getLocationNameSnapshot(),
                fo.getShippingOptionCode(), fo.getShippingOptionName(), fo.getShippingFeeAllocated(),
                fo.getCurrencyCode(), fo.isOrderCanceled(), fo.getEligibleAt(), fo.getCreatedAt(), fo.getUpdatedAt());
    }

    private FulfillmentHoldResponse toHoldResponse(FulfillmentHoldEntity h) {
        return new FulfillmentHoldResponse(
                h.getId(), h.getReason(), h.getNote(), h.getCreatedBy(),
                h.getReleasedAt(), h.getReleasedBy(), h.getCreatedAt());
    }
}

