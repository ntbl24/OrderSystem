package com.abug.inventory.infrastructure.persistence.adapter;

import com.abug.inventory.application.port.out.ClockPort;
import com.abug.inventory.application.port.out.OutboxPort;
import com.abug.inventory.infrastructure.persistence.entity.InventoryOutboxEntity;
import com.abug.inventory.infrastructure.persistence.jpa.InventoryOutboxJpaRepository;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
@RequiredArgsConstructor
public class JpaOutboxAdapter implements OutboxPort {
    private final InventoryOutboxJpaRepository outboxRepository;
    private final ObjectMapper objectMapper;
    private final ClockPort clock;

    @Override
    public void publish(String eventType, UUID aggregateId, Object payload) {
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

