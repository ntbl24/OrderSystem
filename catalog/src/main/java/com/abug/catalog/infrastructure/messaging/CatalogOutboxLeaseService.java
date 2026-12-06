package com.abug.catalog.infrastructure.messaging;

import com.abug.catalog.infrastructure.persistence.integration.CatalogOutboxEntity;
import com.abug.catalog.infrastructure.persistence.integration.CatalogOutboxRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
@Slf4j
public class CatalogOutboxLeaseService {
    private final CatalogOutboxRepository outbox;

    @Transactional
    public List<CatalogOutboxEntity> claimBatch(int batchSize, Duration leaseDuration) {
        Instant now = Instant.now();
        List<CatalogOutboxEntity> events = outbox.claimPendingBatch(now, PageRequest.of(0, batchSize));
        if (events.isEmpty()) {
            return events;
        }
        UUID leaseToken = UUID.randomUUID();
        Instant leaseUntil = now.plus(leaseDuration);
        for (CatalogOutboxEntity event : events) {
            event.claim(leaseToken, leaseUntil);
        }
        return outbox.saveAll(events);
    }

    @Transactional
    public void markPublished(UUID eventId, UUID leaseToken) {
        int updated = outbox.markPublishedIfLeaseMatches(eventId, leaseToken, Instant.now());
        if (updated == 0) {
            log.warn("Skipped marking catalog outbox event {} as published because lease {} is no longer active",
                    eventId, leaseToken);
        }
    }

    @Transactional
    public void recordFailure(CatalogOutboxEntity event, UUID leaseToken, String error, int maxRetries) {
        event.recordFailure(error, Instant.now(), maxRetries);
        int updated = outbox.recordFailureIfLeaseMatches(
                event.getId(),
                leaseToken,
                event.getRetryCount(),
                event.getLastError(),
                event.getNextRetryAt(),
                event.getFailedAt());
        if (updated == 0) {
            log.warn("Skipped recording failure for catalog outbox event {} because lease {} is no longer active",
                    event.getId(), leaseToken);
        }
    }
}

