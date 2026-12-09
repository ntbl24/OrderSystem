package com.abug.order.infrastructure.persistence;

import com.abug.order.application.port.out.CheckoutStore;
import com.abug.order.domain.model.CheckoutSaga;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

@Repository
@RequiredArgsConstructor
public class JpaCheckoutStore implements CheckoutStore {
    private static final long CLAIM_LEASE_SECONDS = 60L;

    private final CheckoutSagaJpaRepository repository;
    private final ObjectMapper json;
    private final Clock clock;

    @Override
    @Transactional
    public CheckoutSaga create(CheckoutSaga saga) {
        CheckoutSagaEntity e = new CheckoutSagaEntity();
        e.id = saga.getId();
        e.key = saga.getKey();
        copy(saga, e);
        repository.saveAndFlush(e);
        return saga;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<CheckoutSaga> find(UUID id) {
        return repository.findById(id).map(this::domain);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<CheckoutSaga> findByKey(String key) {
        return repository.findByKey(key).map(this::domain);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<CheckoutSaga> findByOrder(UUID id) {
        return repository.findByOrderId(id).map(this::domain);
    }

    @Override
    @Transactional
    public <T> T locked(UUID id, Function<CheckoutSaga, T> work) {
        CheckoutSagaEntity e = repository.lockById(id).orElseThrow();
        CheckoutSaga s = domain(e);
        T result = work.apply(s);
        copy(s, e);
        return result;
    }

    @Override
    @Transactional
    public Optional<Claim> claim(Instant now) {
        for (UUID id : repository.due(now, PageRequest.of(0, 10))) {
            CheckoutSagaEntity e = repository.lockById(id).orElseThrow();
            if (e.nextAttemptAt == null || e.nextAttemptAt.isAfter(now)
                    || (e.leaseUntil != null && e.leaseUntil.isAfter(now))) {
                continue;
            }
            e.leaseToken = UUID.randomUUID();
            e.leaseUntil = now.plusSeconds(CLAIM_LEASE_SECONDS);
            return Optional.of(new Claim(id, e.leaseToken, domain(e)));
        }
        return Optional.empty();
    }

    @Override
    @Transactional
    public boolean fenced(Claim claim, Function<CheckoutSaga, Void> work) {
        CheckoutSagaEntity e = repository.lockById(claim.id()).orElseThrow();
        if (!Objects.equals(e.leaseToken, claim.token())
                || e.leaseUntil == null
                || !e.leaseUntil.isAfter(clock.instant())) {
            return false;
        }
        CheckoutSaga s = domain(e);
        if (!Objects.equals(s.getStep(), claim.saga().getStep())) {
            e.leaseUntil = null;
            e.leaseToken = null;
            return false;
        }
        work.apply(s);
        copy(s, e);
        e.leaseUntil = null;
        e.leaseToken = null;
        return true;
    }

    private CheckoutSaga domain(CheckoutSagaEntity e) {
        return json.readValue(e.snapshot, CheckoutSaga.class);
    }

    private void copy(CheckoutSaga s, CheckoutSagaEntity e) {
        e.snapshot = json.writeValueAsString(s);
        e.orderId = s.getOrderId();
        // Retain cart claim after Order creation, even when failed, to preserve one Order per Cart.
        e.activeCartId = s.getOrderId() == null && s.terminal() ? null : s.getCartId();
        e.nextAttemptAt = s.terminal() ? null : s.getNextAttemptAt();
    }
}
