package com.abug.order.infrastructure.persistence;

import com.abug.order.infrastructure.persistence.entity.CheckoutOutboxEntity;
import com.abug.order.infrastructure.persistence.jpa.CheckoutOutboxJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CheckoutOutboxDelivery {
    private static final long DELIVERY_LEASE_SECONDS = 45L;

    private final CheckoutOutboxJpaRepository repository;
    private final Clock clock;

    public record Delivery(UUID id, UUID token, String topic, String key, String body) {}

    @Transactional
    public Optional<Delivery> claim() {
        var now = clock.instant();
        for (UUID id : repository.due(now, PageRequest.of(0, 20))) {
            CheckoutOutboxEntity e = repository.lockById(id).orElseThrow();
            if (e.getPublishedAt() != null
                    || e.getAvailableAt().isAfter(now)
                    || (e.getLeaseUntil() != null && e.getLeaseUntil().isAfter(now))) {
                continue;
            }
            e.lease(UUID.randomUUID(), now.plusSeconds(DELIVERY_LEASE_SECONDS));
            return Optional.of(new Delivery(e.getId(), e.getLeaseToken(), e.getTopic(), e.getSagaId().toString(), e.getBody()));
        }
        return Optional.empty();
    }

    @Transactional
    public void finish(Delivery d, boolean success) {
        var e = repository.lockById(d.id()).orElseThrow();
        if (!Objects.equals(e.getLeaseToken(), d.token()) || !e.getLeaseUntil().isAfter(clock.instant())) {
            return;
        }
        if (success) {
            e.publish(clock.instant());
        } else {
            e.retry(clock.instant().plusSeconds(Math.min(300, 1L << Math.min(8, e.getAttempts()))));
        }
        e.releaseLease();
    }
}
