package com.abug.fulfillment.infrastructure.messaging;

import com.abug.fulfillment.infrastructure.persistence.entity.OutboxEventEntity;
import com.abug.fulfillment.infrastructure.persistence.repository.OutboxEventJpaRepository;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.PageRequest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = {"fulfillment.scheduling.enabled", "fulfillment.kafka.enabled"}, havingValue = "true", matchIfMissing = true)
public class OutboxPublisherWorker {

    private static final int BATCH_SIZE = 20;
    private static final int MAX_ATTEMPTS = 20;

    private final OutboxEventJpaRepository outboxRepository;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final TransactionTemplate transactionTemplate;

    @Scheduled(fixedDelayString = "${fulfillment.scheduling.outbox-poll-ms:1000}")
    public void publishPending() {
        List<UUID> dueIds = outboxRepository.findDueIds(Instant.now(), PageRequest.of(0, BATCH_SIZE));
        for (UUID id : dueIds) {
            processOne(id);
        }
    }

    public void processOne(UUID id) {
        String leaseToken = UUID.randomUUID().toString();
        OutboxEventEntity leased = transactionTemplate.execute(status -> {
            OutboxEventEntity row = outboxRepository.lockById(id).orElse(null);
            if (row == null || row.getPublishedAt() != null || row.isQuarantined()) {
                return null;
            }
            Instant now = Instant.now();
            if (row.getLeaseUntil() != null && row.getLeaseUntil().isAfter(now)) {
                return null;
            }
            row.setLeaseToken(leaseToken);
            row.setLeaseUntil(now.plusSeconds(45));
            return outboxRepository.save(row);
        });
        if (leased == null) {
            return;
        }

        try {
            kafkaTemplate.send(leased.getTopic(), leased.getAggregateId(), leased.getPayload())
                    .get(15, TimeUnit.SECONDS);
            transactionTemplate.executeWithoutResult(status -> {
                outboxRepository.lockById(id).ifPresent(row -> {
                    if (leaseToken.equals(row.getLeaseToken())) {
                        row.setPublishedAt(Instant.now());
                        row.setLeaseToken(null);
                        row.setLeaseUntil(null);
                        outboxRepository.save(row);
                    }
                });
            });
        } catch (Exception ex) {
            log.warn("Failed to publish outbox event id={} type={}: {}", id, leased.getEventType(), ex.getMessage());
            transactionTemplate.executeWithoutResult(status -> {
                outboxRepository.lockById(id).ifPresent(row -> {
                    if (leaseToken.equals(row.getLeaseToken())) {
                        int attempts = row.getAttempts() + 1;
                        row.setAttempts(attempts);
                        row.setLeaseToken(null);
                        row.setLeaseUntil(null);
                        if (attempts >= MAX_ATTEMPTS) {
                            row.setQuarantined(true);
                        } else {
                            long backoffSeconds = Math.min(300L, 1L << Math.min(8, attempts));
                            row.setNextAttemptAt(Instant.now().plusSeconds(backoffSeconds));
                        }
                        outboxRepository.save(row);
                    }
                });
            });
        }
    }
}

