package com.abug.fulfillment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.abug.fulfillment.application.port.out.InventoryGateway;
import com.abug.fulfillment.application.port.out.provider.FulfillmentProvider;
import com.abug.fulfillment.application.usecase.FulfillmentLifecycleService;
import com.abug.fulfillment.application.usecase.FulfillmentOrderService;
import com.abug.fulfillment.common.exception.AppException;
import com.abug.fulfillment.common.exception.ErrorCode;
import com.abug.fulfillment.domain.model.FulfillmentOrderStatus;
import com.abug.fulfillment.domain.model.FulfillmentStatus;
import com.abug.fulfillment.domain.model.InventorySyncStatus;
import com.abug.fulfillment.infrastructure.messaging.OutboxEventWriter;
import com.abug.fulfillment.infrastructure.persistence.entity.FulfillmentItemEntity;
import com.abug.fulfillment.infrastructure.persistence.entity.FulfillmentOrderEntity;
import com.abug.fulfillment.infrastructure.persistence.entity.FulfillmentOrderItemEntity;
import com.abug.fulfillment.infrastructure.persistence.entity.FulfillmentOrderItemReservationEntity;
import com.abug.fulfillment.infrastructure.persistence.entity.FulfillmentShipmentEntity;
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
import com.abug.fulfillment.infrastructure.provider.ManualFulfillmentProvider;
import com.abug.fulfillment.infrastructure.security.SecurityContextCurrentActor;
import com.abug.fulfillment.infrastructure.web.dto.FulfillmentDtos.CancelRequest;
import com.abug.fulfillment.infrastructure.web.dto.FulfillmentDtos.DeliveryOutcomeRequest;
import com.abug.fulfillment.infrastructure.web.dto.FulfillmentDtos.FulfillmentResponse;
import com.abug.fulfillment.infrastructure.web.dto.FulfillmentDtos.PackFulfillmentRequest;
import com.abug.fulfillment.infrastructure.web.dto.FulfillmentDtos.PackItemRequest;
import com.abug.fulfillment.infrastructure.web.dto.FulfillmentDtos.ShipFulfillmentRequest;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;

@ExtendWith(MockitoExtension.class)
class FulfillmentLifecycleServiceTest {

    @Mock private FulfillmentOrderJpaRepository fulfillmentOrderRepository;
    @Mock private FulfillmentOrderItemJpaRepository orderItemRepository;
    @Mock private FulfillmentOrderItemReservationJpaRepository reservationRepository;
    @Mock private FulfillmentHoldJpaRepository holdRepository;
    @Mock private FulfillmentShipmentJpaRepository shipmentRepository;
    @Mock private FulfillmentItemJpaRepository fulfillmentItemRepository;
    @Mock private FulfillmentEventJpaRepository eventRepository;
    @Mock private IdempotencyKeyJpaRepository idempotencyRepository;
    @Mock private AuditLogJpaRepository auditLogRepository;
    @Mock private InventoryGateway inventoryGateway;
    @Mock private OutboxEventWriter outboxWriter;
    @Mock private FulfillmentOrderService fulfillmentOrderService;
    @Mock private SecurityContextCurrentActor currentActor;

    private FulfillmentLifecycleService service;

    @BeforeEach
    void setUp() {
        TransactionTemplate immediateTx = new TransactionTemplate() {
            @Override
            public <T> T execute(TransactionCallback<T> action) {
                return action.doInTransaction(null);
            }

            @Override
            public void executeWithoutResult(Consumer<TransactionStatus> action) {
                action.accept(null);
            }
        };
        FulfillmentProviderRegistry registry = new FulfillmentProviderRegistry(List.of(new ManualFulfillmentProvider()));
        service = new FulfillmentLifecycleService(
                fulfillmentOrderRepository,
                orderItemRepository,
                reservationRepository,
                holdRepository,
                shipmentRepository,
                fulfillmentItemRepository,
                eventRepository,
                idempotencyRepository,
                auditLogRepository,
                registry,
                inventoryGateway,
                outboxWriter,
                fulfillmentOrderService,
                currentActor,
                immediateTx,
                new ObjectMapper()
        );
    }

    @Test
    void pack_whenOrderOnHold_shouldThrowFulfillmentOrderOnHold() {
        // Given
        UUID foId = UUID.randomUUID();
        UUID locId = UUID.randomUUID();
        FulfillmentOrderEntity fo = FulfillmentOrderEntity.create(
                UUID.randomUUID(), "ORD-1", UUID.randomUUID(), FulfillmentOrderStatus.ON_HOLD,
                locId, "WH-1", "Main", UUID.randomUUID(), null, "STD", "Standard",
                20000L, "VND", UUID.randomUUID(), Instant.now(), null);

        when(fulfillmentOrderRepository.lockById(foId)).thenReturn(Optional.of(fo));
        when(currentActor.canAccessLocation(locId.toString())).thenReturn(true);

        var request = new PackFulfillmentRequest(
                List.of(new PackItemRequest(UUID.randomUUID(), 1)), "manual", null, null, null);

        // When / Then
        assertThatThrownBy(() -> service.pack(foId, request, null))
                .isInstanceOf(AppException.class)
                .extracting(ex -> ((AppException) ex).getErrorCode())
                .isEqualTo(ErrorCode.FULFILLMENT_ORDER_ON_HOLD);
    }

    @Test
    void ship_whenInventoryFails_shouldKeepShippedAndMarkInventoryFailed() {
        // Given
        UUID locId = UUID.randomUUID();
        UUID foId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        UUID foItemId = UUID.randomUUID();
        UUID resId = UUID.randomUUID();

        FulfillmentShipmentEntity shipment = FulfillmentShipmentEntity.createCreating(
                UUID.randomUUID(), foId, orderId, locId, UUID.randomUUID(),
                "manual", "fulfillment:1", null);
        shipment.setStatus(FulfillmentStatus.PACKED);

        FulfillmentItemEntity fItem = FulfillmentItemEntity.create(
                shipment.getId(), foItemId, UUID.randomUUID(), UUID.randomUUID(), "SKU-1", "Item", 2);
        FulfillmentOrderItemReservationEntity res = FulfillmentOrderItemReservationEntity.create(
                foItemId, resId, UUID.randomUUID(), locId, 2);

        when(shipmentRepository.lockById(shipment.getId())).thenReturn(Optional.of(shipment));
        when(shipmentRepository.findById(shipment.getId())).thenReturn(Optional.of(shipment));
        when(currentActor.canAccessLocation(locId.toString())).thenReturn(true);
        when(currentActor.currentActorId()).thenReturn("staff-1");
        when(fulfillmentItemRepository.findByFulfillmentId(shipment.getId())).thenReturn(List.of(fItem));
        when(reservationRepository.findByFulfillmentOrderItemIdIn(List.of(foItemId))).thenReturn(List.of(res));

        String expectedKey = "fulfillment:" + shipment.getId() + ":consume:" + resId;
        doThrow(new AppException(ErrorCode.INVENTORY_CONSUME_FAILED))
                .when(inventoryGateway).consumeReservation(eq(resId), eq(2), eq(expectedKey), any());
        when(fulfillmentOrderService.toFulfillmentResponse(shipment))
                .thenAnswer(inv -> new FulfillmentResponse(
                        shipment.getId(), foId, orderId, locId, "manual",
                        shipment.getStatus(), shipment.getTrackingNumber(), shipment.getTrackingUrl(),
                        shipment.getProviderReference(), shipment.getInventorySyncStatus(),
                        shipment.getPackedAt(), shipment.getShippedAt(), shipment.getDeliveredAt(),
                        shipment.getCanceledAt(), shipment.getCancelReason(), List.of(), List.of(),
                        shipment.getCreatedAt(), shipment.getUpdatedAt()));

        // When
        FulfillmentResponse result = service.ship(shipment.getId(), new ShipFulfillmentRequest("TRK-1", null, null), null);

        // Then: physical SHIPPED state is NEVER rolled back on Inventory failure
        assertThat(result.status()).isEqualTo(FulfillmentStatus.SHIPPED);
        assertThat(result.inventorySyncStatus()).isEqualTo(InventorySyncStatus.FAILED);
    }

    @Test
    void cancelFulfillment_whenAlreadyShipped_shouldThrowFulfillmentAlreadyShipped() {
        // Given
        UUID locId = UUID.randomUUID();
        FulfillmentShipmentEntity shipment = FulfillmentShipmentEntity.createCreating(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), locId, UUID.randomUUID(),
                "manual", "fulfillment:1", null);
        shipment.setStatus(FulfillmentStatus.SHIPPED);

        when(shipmentRepository.findById(shipment.getId())).thenReturn(Optional.of(shipment));
        when(currentActor.canAccessLocation(locId.toString())).thenReturn(true);

        // When / Then
        assertThatThrownBy(() -> service.cancelFulfillment(shipment.getId(), new CancelRequest("mistake")))
                .isInstanceOf(AppException.class)
                .extracting(ex -> ((AppException) ex).getErrorCode())
                .isEqualTo(ErrorCode.FULFILLMENT_ALREADY_SHIPPED);
    }

    @Test
    void deliver_whenAlreadyDelivered_shouldBeIdempotent() {
        // Given
        UUID locId = UUID.randomUUID();
        FulfillmentShipmentEntity shipment = FulfillmentShipmentEntity.createCreating(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), locId, UUID.randomUUID(),
                "manual", "fulfillment:1", null);
        shipment.setStatus(FulfillmentStatus.DELIVERED);

        when(shipmentRepository.lockById(shipment.getId())).thenReturn(Optional.of(shipment));
        when(currentActor.canAccessLocation(locId.toString())).thenReturn(true);

        // When
        service.deliver(shipment.getId(), new DeliveryOutcomeRequest("retry", null));

        // Then
        verify(outboxWriter, org.mockito.Mockito.never()).enqueue(any(), any(), any(), any(), any());
    }
}

