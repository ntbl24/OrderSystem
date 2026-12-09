package com.abug.inventory.infrastructure.messaging;

import com.abug.inventory.application.port.out.ClockPort;
import com.abug.inventory.infrastructure.persistence.entity.InventoryOutboxEntity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.util.*;
import java.util.concurrent.TimeUnit;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

@Component
@ConditionalOnProperty(name = "app.checkout.enabled", havingValue = "true")
public class InventoryCheckoutOutboxPublisher {
    private final EntityManager em;
    private final ClockPort clock;
    private final KafkaTemplate<String, String> kafka;
    private final TransactionTemplate tx;
    public InventoryCheckoutOutboxPublisher(EntityManager em, ClockPort clock,
            KafkaTemplate<String, String> kafka, PlatformTransactionManager manager) {
        this.em = em; this.clock = clock; this.kafka = kafka;
        this.tx = new TransactionTemplate(manager);
        tx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }
    record Job(UUID id, UUID token, String topic, String key, String payload) {}

    @Scheduled(fixedDelayString = "${app.checkout.outbox-poll-ms:1000}")
    public void publish() {
        // One bounded lease at a time: no batch of jobs can expire while earlier sends await acknowledgment.
        for (int i = 0; i < 25; i++) {
            Job job = tx.execute(status -> claim());
            if (job == null) return;
            boolean acknowledged = false;
            try {
                kafka.send(job.topic(), job.key(), job.payload()).get(15, TimeUnit.SECONDS);
                acknowledged = true;
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            } catch (Exception sendFailure) {
                // Retained with bounded backoff; no payload or secrets are logged.
            }
            boolean sent = acknowledged;
            tx.executeWithoutResult(status -> {
                var row = em.find(InventoryOutboxEntity.class, job.id(), LockModeType.PESSIMISTIC_WRITE);
                if (row == null || !row.ownedBy(job.token())) return; // Fenced stale publisher.
                if (sent) row.markPublished(clock.now()); else row.retry(clock.now());
            });
            if (Thread.currentThread().isInterrupted()) return;
        }
    }
    private Job claim() {
        var now = clock.now();
        var rows = em.createQuery("select o from InventoryOutboxEntity o where o.topic is not null "
                + "and o.publishedAt is null and (o.quarantined is null or o.quarantined = false) "
                + "and (o.leaseUntil is null or o.leaseUntil <= :now) "
                + "and (o.nextAttemptAt is null or o.nextAttemptAt <= :now) order by o.createdAt", InventoryOutboxEntity.class)
                .setParameter("now", now).setMaxResults(1).setLockMode(LockModeType.PESSIMISTIC_WRITE).getResultList();
        if (rows.isEmpty()) return null;
        var row = rows.getFirst();
        return new Job(row.getId(), row.claim(now), row.getTopic(), row.getAggregateId().toString(), row.getPayload());
    }
}
