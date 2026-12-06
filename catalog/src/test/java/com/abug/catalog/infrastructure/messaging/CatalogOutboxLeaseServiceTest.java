package com.abug.catalog.infrastructure.messaging;

import com.abug.catalog.infrastructure.persistence.integration.CatalogOutboxEntity;
import com.abug.catalog.infrastructure.persistence.integration.CatalogOutboxRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class CatalogOutboxLeaseServiceTest {
    @Autowired
    private CatalogOutboxLeaseService leaseService;

    @Autowired
    private CatalogOutboxRepository outboxRepository;

    @BeforeEach
    void cleanUp() {
        outboxRepository.deleteAll();
    }

    @Test
    void claimBatch_shouldPreventSecondWorkerFromClaimingSameEventsUntilLeaseExpires() {
        CatalogOutboxEntity event = CatalogOutboxEntity.create(
                UUID.randomUUID(), "ProductPublished", UUID.randomUUID(), "{\"id\":1}");
        outboxRepository.save(event);

        List<CatalogOutboxEntity> firstClaim = leaseService.claimBatch(10, Duration.ofMinutes(5));
        List<CatalogOutboxEntity> secondClaim = leaseService.claimBatch(10, Duration.ofMinutes(5));

        assertThat(firstClaim).hasSize(1);
        assertThat(firstClaim.get(0).getLeaseToken()).isNotNull();
        assertThat(firstClaim.get(0).getLeaseUntil()).isAfter(Instant.now());
        assertThat(secondClaim).isEmpty();
    }

    @Test
    void claimBatch_whenLeaseExpired_shouldReclaimAndFenceStaleCompletion() {
        CatalogOutboxEntity event = CatalogOutboxEntity.create(
                UUID.randomUUID(), "ProductPublished", UUID.randomUUID(), "{\"id\":2}");
        UUID staleToken = UUID.randomUUID();
        event.claim(staleToken, Instant.now().minusSeconds(10));
        outboxRepository.save(event);

        List<CatalogOutboxEntity> reclaimed = leaseService.claimBatch(10, Duration.ofMinutes(5));
        assertThat(reclaimed).hasSize(1);
        UUID activeToken = reclaimed.get(0).getLeaseToken();
        assertThat(activeToken).isNotNull().isNotEqualTo(staleToken);

        leaseService.markPublished(event.getId(), staleToken);
        CatalogOutboxEntity afterStaleAttempt = outboxRepository.findById(event.getId()).orElseThrow();
        assertThat(afterStaleAttempt.getPublishedAt()).isNull();
        assertThat(afterStaleAttempt.getLeaseToken()).isEqualTo(activeToken);

        leaseService.markPublished(event.getId(), activeToken);
        CatalogOutboxEntity afterValidAttempt = outboxRepository.findById(event.getId()).orElseThrow();
        assertThat(afterValidAttempt.getPublishedAt()).isNotNull();
        assertThat(afterValidAttempt.getLeaseToken()).isNull();
        assertThat(afterValidAttempt.getLeaseUntil()).isNull();
    }

    @Test
    void recordFailure_whenLeaseMatches_shouldUpdateRetryStateAndClearLease() {
        CatalogOutboxEntity event = CatalogOutboxEntity.create(
                UUID.randomUUID(), "ProductPublished", UUID.randomUUID(), "{\"id\":3}");
        outboxRepository.save(event);

        List<CatalogOutboxEntity> claimed = leaseService.claimBatch(10, Duration.ofMinutes(5));
        CatalogOutboxEntity claimedEvent = claimed.get(0);

        leaseService.recordFailure(claimedEvent, claimedEvent.getLeaseToken(), "broker down", 10);

        CatalogOutboxEntity updated = outboxRepository.findById(event.getId()).orElseThrow();
        assertThat(updated.getRetryCount()).isEqualTo(1);
        assertThat(updated.getLastError()).isEqualTo("broker down");
        assertThat(updated.getNextRetryAt()).isAfter(Instant.now());
        assertThat(updated.getLeaseToken()).isNull();
        assertThat(updated.getLeaseUntil()).isNull();
    }
}

