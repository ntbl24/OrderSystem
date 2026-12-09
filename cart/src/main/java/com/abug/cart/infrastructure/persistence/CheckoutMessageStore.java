package com.abug.cart.infrastructure.persistence;

import jakarta.persistence.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.*;

@Repository
@ConditionalOnProperty(name="app.checkout.enabled", havingValue="true")
public class CheckoutMessageStore {
    @PersistenceContext private EntityManager em;
    public CheckoutMessageEntity byMessage(UUID id) {
        return em.find(CheckoutMessageEntity.class,id);
    }

    public CheckoutMessageEntity byOperation(UUID saga, String operation) {
        return em.createQuery("select m from CheckoutMessageEntity m where m.sagaId=:s and m.operationId=:o", CheckoutMessageEntity.class)
                .setParameter("s",saga).setParameter("o",operation)
                .getResultStream()
                .findFirst()
                .orElse(null);
    }

    public void add(CheckoutMessageEntity message) { em.persist(message); }

    public record Delivery(UUID id, UUID token, UUID saga, String json) {}

    @Transactional
    public List<Delivery> claim(Instant now) {
        List<CheckoutMessageEntity> rows = em.createQuery("select m from CheckoutMessageEntity m where m.sent=false " +
                        "and m.reply is not null " +
                        "and (m.nextAttempt is null or m.nextAttempt<=:now) " +
                        "and (m.leaseUntil is null or m.leaseUntil<=:now) " +
                        "order by m.createdAt", CheckoutMessageEntity.class)
                .setParameter("now",now)
                .setMaxResults(5)
                .setLockMode(LockModeType.PESSIMISTIC_WRITE)
                .getResultList();
        List<Delivery> deliveries = new ArrayList<>();
        for (CheckoutMessageEntity row : rows) {
            row.lease(UUID.randomUUID(), now.plusSeconds(60));
            deliveries.add(new Delivery(row.getMessageId(),row.getLeaseToken(),row.getSagaId(),row.getReply()));
        }
        return deliveries;
    }
    @Transactional
    public void finish(Delivery delivery, boolean success, Instant now) {
        CheckoutMessageEntity row = em.find(CheckoutMessageEntity.class, delivery.id(),LockModeType.PESSIMISTIC_WRITE);
        if (row==null || !Objects.equals(row.getLeaseToken(),delivery.token()) || row.getLeaseUntil()==null || !row.getLeaseUntil().isAfter(now))
            return;
        row.finishSent(success, now);
    }
}
