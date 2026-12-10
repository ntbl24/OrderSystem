package com.abug.fulfillment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.abug.fulfillment.application.port.out.provider.FulfillmentProvider;
import com.abug.fulfillment.application.usecase.OrderFulfillmentIntakeService;
import com.abug.fulfillment.common.util.PayloadHasher;
import com.abug.fulfillment.domain.model.FulfillmentOrderStatus;
import com.abug.fulfillment.domain.model.FulfillmentStatus;
import com.abug.fulfillment.infrastructure.configuration.FulfillmentProperties;
import com.abug.fulfillment.infrastructure.messaging.OrderFulfillmentEvents.OrderCanceledPayload;
import com.abug.fulfillment.infrastructure.messaging.OutboxEventWriter;
import com.abug.fulfillment.infrastructure.persistence.entity.FulfillmentAddressEntity;
import com.abug.fulfillment.infrastructure.persistence.entity.FulfillmentOrderEntity;
import com.abug.fulfillment.infrastructure.persistence.entity.FulfillmentOrderItemEntity;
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
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.ObjectMapper;

@ExtendWith(MockitoExtension.class)
class OrderFulfillmentIntakeServiceTest {

    @Mock private InboxEventJpaRepository inboxRepository;
    @Mock private FulfillmentOrderJpaRepository fulfillmentOrderRepository;
    @Mock private FulfillmentOrderItemJpaRepository fulfillmentOrderItemRepository;
    @Mock private FulfillmentOrderItemReservationJpaRepository reservationRepository;
    @Mock private FulfillmentAddressJpaRepository addressRepository;
    @Mock private FulfillmentOriginAddressJpaRepository originAddressRepository;
    @Mock private FulfillmentShipmentJpaRepository shipmentRepository;
    @Mock private FulfillmentProviderRegistry providerRegistry;
    @Mock private FulfillmentProvider fulfillmentProvider;
    @Mock private OutboxEventWriter outboxWriter;

    private FulfillmentProperties properties;
    private OrderFulfillmentIntakeService service;

    private static final UUID DEFAULT_LOC = UUID.fromString("00000000-0000-0000-0000-000000000001");

    @BeforeEach
    void setUp() {
        properties = new FulfillmentProperties();
        properties.setDefaultLocationId(DEFAULT_LOC);
        properties.setDefaultLocationCode("WH-HCM-01");
        properties.setDefaultLocationName("HCM Main");
        service = new OrderFulfillmentIntakeService(
                inboxRepository,
                fulfillmentOrderRepository,
                fulfillmentOrderItemRepository,
                reservationRepository,
                addressRepository,
                originAddressRepository,
                shipmentRepository,
                providerRegistry,
                outboxWriter,
                properties,
                new ObjectMapper()
        );
    }

    @Test
    void acceptRawEvent_whenOrderFulfillmentEligible_shouldCreateFulfillmentOrderAndOutbox() {
        // Given
        UUID msgId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        UUID itemId = UUID.randomUUID();
        UUID resId = UUID.randomUUID();
        String raw = """
                {
                  "messageId": "%s",
                  "eventType": "order.fulfillment_eligible",
                  "correlationId": "corr-1",
                  "payload": {
                    "orderId": "%s",
                    "orderNumber": "ORD-1001",
                    "buyerId": "%s",
                    "eligibleAt": "2026-12-09T10:00:00Z",
                    "shippingAddress": {
                      "recipientName": "Nguyen Van A",
                      "phone": "0901234567",
                      "addressLine": "123 Le Loi",
                      "ward": "Ben Nghe",
                      "district": "District 1",
                      "province": "HCM",
                      "countryCode": "VN"
                    },
                    "shippingMethod": {
                      "shippingOptionId": "%s",
                      "code": "STANDARD",
                      "name": "Standard",
                      "fee": 20000,
                      "currencyCode": "VND"
                    },
                    "items": [
                      {
                        "orderItemId": "%s",
                        "productId": "%s",
                        "variantId": "%s",
                        "sku": "SKU-1",
                        "productName": "Phone Case",
                        "quantity": 2,
                        "requiresShipping": true
                      }
                    ],
                    "reservationAllocations": [
                      {
                        "reservationId": "%s",
                        "orderItemId": "%s",
                        "locationId": "%s",
                        "quantity": 2
                      }
                    ]
                  }
                }
                """.formatted(msgId, orderId, UUID.randomUUID(), UUID.randomUUID(),
                itemId, UUID.randomUUID(), UUID.randomUUID(), resId, itemId, DEFAULT_LOC);

        when(inboxRepository.findById(msgId)).thenReturn(Optional.empty());
        when(fulfillmentOrderRepository.findByOrderIdAndLocationId(orderId, DEFAULT_LOC)).thenReturn(Optional.empty());
        when(addressRepository.save(any(FulfillmentAddressEntity.class))).thenAnswer(i -> i.getArgument(0));
        when(originAddressRepository.save(any(FulfillmentOriginAddressEntity.class))).thenAnswer(i -> i.getArgument(0));
        when(fulfillmentOrderRepository.save(any(FulfillmentOrderEntity.class))).thenAnswer(i -> i.getArgument(0));
        when(fulfillmentOrderItemRepository.save(any(FulfillmentOrderItemEntity.class))).thenAnswer(i -> i.getArgument(0));

        // When
        service.acceptRawEvent(raw);

        // Then
        verify(fulfillmentOrderRepository).save(any(FulfillmentOrderEntity.class));
        verify(reservationRepository).save(any());
        verify(outboxWriter).enqueue(eq("FulfillmentOrder"), any(), eq("fulfillment_order.created"), eq("corr-1"), any());
        verify(inboxRepository).save(any(InboxEventEntity.class));
    }

    @Test
    void acceptRawEvent_whenDuplicateMessageId_shouldBeIdempotent() {
        // Given
        UUID msgId = UUID.randomUUID();
        String raw = """
                {"messageId":"%s","eventType":"order.canceled","payload":{"orderId":"%s"}}
                """.formatted(msgId, UUID.randomUUID());
        when(inboxRepository.findById(msgId))
                .thenReturn(Optional.of(InboxEventEntity.create(msgId, "order.canceled", PayloadHasher.sha256(raw))));

        // When
        service.acceptRawEvent(raw);

        // Then
        verify(fulfillmentOrderRepository, never()).lockAllByOrderId(any());
    }

    @Test
    void handleOrderCanceled_whenShipmentAlreadyShipped_shouldEmitCancelBlocked() {
        // Given
        UUID orderId = UUID.randomUUID();
        FulfillmentOrderEntity fo = FulfillmentOrderEntity.create(
                orderId, "ORD-1", UUID.randomUUID(), FulfillmentOrderStatus.IN_PROGRESS,
                DEFAULT_LOC, "WH-1", "Main", UUID.randomUUID(), null, "STD", "Standard",
                20000L, "VND", UUID.randomUUID(), Instant.now(), null);
        FulfillmentShipmentEntity shipped = FulfillmentShipmentEntity.createCreating(
                UUID.randomUUID(), fo.getId(), orderId, DEFAULT_LOC, UUID.randomUUID(),
                "manual", "fulfillment:1", null);
        shipped.setStatus(FulfillmentStatus.SHIPPED);

        when(fulfillmentOrderRepository.lockAllByOrderId(orderId)).thenReturn(List.of(fo));
        when(shipmentRepository.findByFulfillmentOrderIdOrderByCreatedAtAsc(fo.getId())).thenReturn(List.of(shipped));

        // When
        service.handleOrderCanceled(new OrderCanceledPayload(orderId, "BUYER_CANCEL"), "corr-2");

        // Then
        assertThat(fo.isOrderCanceled()).isTrue();
        assertThat(fo.getStatus()).isEqualTo(FulfillmentOrderStatus.IN_PROGRESS);
        verify(outboxWriter).enqueue(eq("FulfillmentOrder"), eq(fo.getId().toString()),
                eq("fulfillment_order.cancel_blocked"), eq("corr-2"), any());
    }
}

