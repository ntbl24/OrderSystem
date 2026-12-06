package com.abug.catalog.infrastructure.persistence.integration;

import com.abug.catalog.application.port.out.CatalogEventPort;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.ObjectMapper;

@Repository
@RequiredArgsConstructor
public class JpaCatalogEventAdapter implements CatalogEventPort {
    private final CatalogOutboxRepository outbox;
    private final ObjectMapper objectMapper;

    @Override
    public void record(String eventType, UUID aggregateId) {
        UUID eventId = UUID.randomUUID();
        Instant now = Instant.now();
        Map<String, Object> envelope = Map.of(
                "schemaVersion", 1,
                "eventId", eventId.toString(),
                "eventType", eventType,
                "occurredAt", now.toString(),
                "aggregateId", aggregateId.toString(),
                "data", Map.of("id", aggregateId.toString())
        );
        String payload = objectMapper.writeValueAsString(envelope);
        outbox.save(CatalogOutboxEntity.create(eventId, eventType, aggregateId, payload));
    }
}
