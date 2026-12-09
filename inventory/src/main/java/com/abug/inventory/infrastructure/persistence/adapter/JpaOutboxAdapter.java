package com.abug.inventory.infrastructure.persistence.adapter;

import com.abug.inventory.application.port.out.ClockPort;
import com.abug.inventory.application.port.out.OutboxPort;
import com.abug.inventory.infrastructure.messaging.InventoryCheckoutWire.Envelope;
import com.abug.inventory.infrastructure.persistence.entity.InventoryCheckoutEntity;
import com.abug.inventory.infrastructure.persistence.entity.InventoryOutboxEntity;
import com.abug.inventory.infrastructure.persistence.jpa.InventoryOutboxJpaRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class JpaOutboxAdapter implements OutboxPort {
    private final InventoryOutboxJpaRepository outboxRepository;
    private final ObjectMapper objectMapper;
    private final ClockPort clock;
    private final EntityManager entityManager;

    @Value("${app.checkout.events-topic:checkout.inventory.events.v1}")
    private String eventsTopic;

    public void publishCheckout(String type, UUID sagaId, UUID orderId, String operationId, Object payload) {
        UUID id = UUID.randomUUID();
        var envelope = new Envelope(id, 1, type, "inventory", sagaId, orderId, operationId, clock.now(), payload);
        var row = InventoryOutboxEntity.create(id, type, sagaId, objectMapper.writeValueAsString(envelope), clock.now());
        row.routeTo(eventsTopic);
        outboxRepository.save(row);
    }

    private void correlateExpiry(Object payload) {
        var reference = objectMapper.valueToTree(payload).path("referenceId");
        if (!reference.isString() || reference.stringValue().isBlank()) {
            return;
        }
        UUID orderId;
        try {
            orderId = UUID.fromString(reference.stringValue());
        } catch (IllegalArgumentException legacyReference) {
            return;
        }
        var state = entityManager.find(InventoryCheckoutEntity.class, orderId, LockModeType.PESSIMISTIC_WRITE);
        if (state == null || !InventoryCheckoutEntity.STATE_HELD.equals(state.getState())) {
            return;
        }
        state.transition(InventoryCheckoutEntity.STATE_EXPIRED);
        publishCheckout(
                "InventoryReservationExpired",
                state.getSagaId(),
                orderId,
                state.getReserveOperationId(),
                Map.of("referenceId", orderId)
        );
    }

    @Override
    public void publish(String eventType, UUID aggregateId, Object payload) {
        if ("ReservationExpired".equals(eventType)) {
            correlateExpiry(payload);
        }
        String json = objectMapper.writeValueAsString(payload);
        outboxRepository.save(InventoryOutboxEntity.create(
                UUID.randomUUID(),
                eventType,
                aggregateId,
                json,
                clock.now()
        ));
    }
}

