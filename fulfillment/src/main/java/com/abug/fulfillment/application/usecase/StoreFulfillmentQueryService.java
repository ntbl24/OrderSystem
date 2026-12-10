package com.abug.fulfillment.application.usecase;

import com.abug.fulfillment.common.exception.AppException;
import com.abug.fulfillment.common.exception.ErrorCode;
import com.abug.fulfillment.infrastructure.persistence.entity.FulfillmentOrderEntity;
import com.abug.fulfillment.infrastructure.persistence.entity.FulfillmentShipmentEntity;
import com.abug.fulfillment.infrastructure.persistence.repository.FulfillmentEventJpaRepository;
import com.abug.fulfillment.infrastructure.persistence.repository.FulfillmentItemJpaRepository;
import com.abug.fulfillment.infrastructure.persistence.repository.FulfillmentOrderJpaRepository;
import com.abug.fulfillment.infrastructure.persistence.repository.FulfillmentShipmentJpaRepository;
import com.abug.fulfillment.infrastructure.security.SecurityContextCurrentActor;
import com.abug.fulfillment.infrastructure.web.dto.FulfillmentDtos.FulfillmentEventResponse;
import com.abug.fulfillment.infrastructure.web.dto.FulfillmentDtos.FulfillmentItemResponse;
import com.abug.fulfillment.infrastructure.web.dto.FulfillmentDtos.StoreFulfillmentViewResponse;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class StoreFulfillmentQueryService {

    private final FulfillmentOrderJpaRepository fulfillmentOrderRepository;
    private final FulfillmentShipmentJpaRepository shipmentRepository;
    private final FulfillmentItemJpaRepository fulfillmentItemRepository;
    private final FulfillmentEventJpaRepository eventRepository;
    private final SecurityContextCurrentActor currentActor;

    @Transactional(readOnly = true)
    public List<StoreFulfillmentViewResponse> getOrderFulfillments(UUID orderId) {
        List<FulfillmentOrderEntity> orders = fulfillmentOrderRepository.findByOrderId(orderId);
        if (orders.isEmpty()) {
            throw new AppException(ErrorCode.ORDER_NOT_FOUND);
        }

        if (!currentActor.isAdmin()) {
            String actorId = currentActor.currentActorId();
            boolean authorized = orders.stream()
                    .allMatch(fo -> fo.getBuyerId() != null && fo.getBuyerId().toString().equals(actorId));
            if (!authorized) {
                throw new AppException(ErrorCode.UNAUTHORIZED);
            }
        }

        List<FulfillmentShipmentEntity> shipments = shipmentRepository.findByOrderIdOrderByCreatedAtAsc(orderId);
        return shipments.stream()
                .map(s -> {
                    List<FulfillmentItemResponse> items = fulfillmentItemRepository.findByFulfillmentId(s.getId()).stream()
                            .map(i -> new FulfillmentItemResponse(
                                    i.getId(), i.getFulfillmentOrderItemId(), i.getOrderItemId(),
                                    i.getVariantId(), i.getSku(), i.getProductName(), i.getQuantity()))
                            .toList();
                    List<FulfillmentEventResponse> events = eventRepository.findByFulfillmentIdOrderByHappenedAtAsc(s.getId()).stream()
                            .map(e -> new FulfillmentEventResponse(
                                    e.getId(), e.getEventType(), e.getStatus(), e.getDescription(),
                                    e.getLocationText(), e.getHappenedAt(), e.getSource()))
                            .toList();
                    return new StoreFulfillmentViewResponse(
                            s.getId(), s.getOrderId(), s.getStatus(), s.getProviderId(),
                            s.getTrackingNumber(), s.getTrackingUrl(),
                            s.getPackedAt(), s.getShippedAt(), s.getDeliveredAt(),
                            items, events);
                })
                .toList();
    }
}

