package com.abug.order.infrastructure.persistence;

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
            var e = repository.lockById(id).orElseThrow();
            if (e.publishedAt != null
                    || e.availableAt.isAfter(now)
                    || (e.leaseUntil != null && e.leaseUntil.isAfter(now))) {
                continue;
            }
            e.leaseToken = UUID.randomUUID();
            e.leaseUntil = now.plusSeconds(DELIVERY_LEASE_SECONDS);
            return Optional.of(new Delivery(e.id, e.leaseToken, e.topic, e.sagaId.toString(), e.body));
        }
        return Optional.empty();
    }

    @Transactional
    public void finish(Delivery d, boolean success) {
        var e = repository.lockById(d.id()).orElseThrow();
        if (!Objects.equals(e.leaseToken, d.token()) || !e.leaseUntil.isAfter(clock.instant())) {
            return;
        }
        if (success) {
            e.publishedAt = clock.instant();
        } else {
            e.attempts++;
            e.availableAt = clock.instant().plusSeconds(Math.min(300, 1L << Math.min(8, e.attempts)));
        }
        e.leaseToken = null;
        e.leaseUntil = null;
    }
}
