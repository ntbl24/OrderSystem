package com.abug.order.infrastructure.persistence.adapter;

import com.abug.order.application.port.out.CheckoutStore;
import com.abug.order.domain.model.CheckoutSaga;
import com.abug.order.infrastructure.persistence.jpa.CheckoutSagaJpaRepository;
import com.abug.order.infrastructure.persistence.entity.CheckoutSagaEntity;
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
        CheckoutSagaEntity e = new CheckoutSagaEntity(saga.getId(), saga.getKey());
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
            if (e.getNextAttemptAt() == null || e.getNextAttemptAt().isAfter(now)
                    || (e.getLeaseUntil() != null && e.getLeaseUntil().isAfter(now))) {
                continue;
            }
            e.lease(UUID.randomUUID(), now.plusSeconds(CLAIM_LEASE_SECONDS));
            return Optional.of(new Claim(id, e.getLeaseToken(), domain(e)));
        }
        return Optional.empty();
    }

    @Override
    @Transactional
    public boolean fenced(Claim claim, Function<CheckoutSaga, Void> work) {
        CheckoutSagaEntity e = repository.lockById(claim.id()).orElseThrow();
        if (!Objects.equals(e.getLeaseToken(), claim.token())
                || e.getLeaseUntil() == null
                || !e.getLeaseUntil().isAfter(clock.instant())) {
            return false;
        }
        CheckoutSaga s = domain(e);
        if (!Objects.equals(s.getStep(), claim.saga().getStep())) {
            e.releaseLease();
            return false;
        }
        work.apply(s);
        copy(s, e);
        e.releaseLease();
        return true;
    }

    private CheckoutSaga domain(CheckoutSagaEntity e) {
        return json.readValue(e.getSnapshot(), CheckoutSaga.class);
    }

    private void copy(CheckoutSaga s, CheckoutSagaEntity e) {
        e.additional(s.getOrderId() == null && s.terminal() ? null : s.getCartId(), s.getOrderId(), json.writeValueAsString(s),s.terminal() ? null : s.getNextAttemptAt());

    }
}
