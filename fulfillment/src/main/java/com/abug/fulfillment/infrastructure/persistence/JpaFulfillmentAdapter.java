package com.abug.fulfillment.infrastructure.persistence;

import com.abug.fulfillment.domain.OrderId;
import com.abug.fulfillment.application.port.out.FulfillmentRepository;

import com.abug.fulfillment.domain.*;
import java.util.*;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;

@Repository
@RequiredArgsConstructor
@Transactional
public class JpaFulfillmentAdapter implements FulfillmentRepository {
    private final FulfillmentJpaRepository repository;

    public Optional<Fulfillment> findById(FulfillmentId id) {
        return repository.findById(id.value()).filter(e -> !e.isDeleted()).map(FulfillmentPersistenceMapper::domain);
    }

    public boolean existsById(FulfillmentId id) {
        return findById(id).isPresent();
    }

    public void deleteById(FulfillmentId id) {
        repository.findById(id.value()).ifPresent(e -> e.delete());
    }

    public Fulfillment save(Fulfillment d) {
        var e = repository.lockById(d.getId().value()).orElseGet(FulfillmentEntity::new);
        if (e.getVersion() != null && d.getVersion() != null && !Objects.equals(e.getVersion(), d.getVersion()))
            throw new org.springframework.orm.ObjectOptimisticLockingFailureException(FulfillmentEntity.class, d.getId());
        FulfillmentPersistenceMapper.copy(d, e);
        return FulfillmentPersistenceMapper.domain(repository.saveAndFlush(e));
    }

    public Optional<Fulfillment> findByOrderId(OrderId orderId) {
        return repository.findByOrderId(orderId.value()).map(FulfillmentPersistenceMapper::domain);
    }

    public Optional<Fulfillment> findByTrackingNumber(TrackingNumber trackingNumber) {
        return repository.findByTrackingNumber(trackingNumber.value()).map(FulfillmentPersistenceMapper::domain);
    }
}
