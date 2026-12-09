package com.abug.fulfillment.infrastructure.messaging;

import com.abug.fulfillment.infrastructure.configuration.FulfillmentProperties;
import com.abug.fulfillment.infrastructure.persistence.entity.OutboxEventEntity;
import com.abug.fulfillment.infrastructure.persistence.repository.OutboxEventJpaRepository;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
@RequiredArgsConstructor
public class OutboxEventWriter {

    private final OutboxEventJpaRepository outboxRepository;
    private final ObjectMapper objectMapper;
    private final FulfillmentProperties properties;

    public void enqueue(
            String aggregateType,
            String aggregateId,
            String eventType,
            String correlationId,
            Map<String, Object> payload) {
        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("messageId", UUID.randomUUID().toString());
        envelope.put("schemaVersion", 1);
        envelope.put("eventType", eventType);
        envelope.put("producer", "fulfillment");
        envelope.put("aggregateType", aggregateType);
        envelope.put("aggregateId", aggregateId);
        envelope.put("correlationId", correlationId);
        envelope.put("occurredAt", Instant.now().toString());
        envelope.put("payload", payload);

        String json = objectMapper.writeValueAsString(envelope);
        String topic = properties.getKafka().getTopics().getFulfillmentEvents();
        outboxRepository.save(OutboxEventEntity.create(
                aggregateType, aggregateId, eventType, topic, json, correlationId));
    }
}

