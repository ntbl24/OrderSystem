package com.abug.catalog.infrastructure.messaging;

import com.abug.catalog.infrastructure.persistence.integration.CatalogOutboxEntity;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class CatalogOutboxPublisher {
    private static final String TOPIC = "catalog-events";
    private static final int BATCH_SIZE = 100;
    private static final int MAX_RETRIES = 10;
    private static final Duration LEASE_DURATION = Duration.ofMinutes(10);

    private final CatalogOutboxLeaseService leaseService;
    private final KafkaTemplate<String, String> kafkaTemplate;

    @Scheduled(fixedDelayString = "${catalog.outbox.poll-interval:3000}")
    public void publishPending() {
        List<CatalogOutboxEntity> events = leaseService.claimBatch(BATCH_SIZE, LEASE_DURATION);
        for (CatalogOutboxEntity event : events) {
            try {
                kafkaTemplate.send(TOPIC, event.getAggregateId().toString(), event.getPayload())
                        .get(5, TimeUnit.SECONDS);
                leaseService.markPublished(event.getId(), event.getLeaseToken());
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                log.warn("Catalog outbox publishing interrupted at event {}", event.getId());
                return;
            } catch (Exception exception) {
                log.error("Catalog outbox publish failed for event {} (attempt {})",
                        event.getId(), event.getRetryCount() + 1, exception);
                leaseService.recordFailure(event, event.getLeaseToken(), exception.getMessage(), MAX_RETRIES);
            }
        }
    }
}
