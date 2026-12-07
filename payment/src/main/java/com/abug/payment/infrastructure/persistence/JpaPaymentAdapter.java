package com.abug.payment.infrastructure.persistence;

import com.abug.payment.application.port.out.PaymentRepository;
import com.abug.payment.common.exception.AppException;
import com.abug.payment.common.exception.ErrorCode;
import com.abug.payment.domain.valueobject.OrderId;
import com.abug.payment.domain.model.Payment;
import com.abug.payment.domain.valueobject.PaymentId;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
@Transactional
public class JpaPaymentAdapter implements PaymentRepository {
    private final JpaPaymentRepository repository;

    @Override
    @Transactional(readOnly = true)
    public Optional<Payment> findById(PaymentId id) {
        return repository.findById(id.value()).map(PaymentPersistenceMapper::toDomain);
    }

    @Override
    public Optional<Payment> lockById(PaymentId id) {
        return repository.lockById(id.value()).map(PaymentPersistenceMapper::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Payment> findByOrderId(OrderId orderId) {
        return repository.findByOrderId(orderId.value()).map(PaymentPersistenceMapper::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Payment> findByAttemptIdempotencyKey(String idempotencyKey) {
        return repository.findByAttemptIdempotencyKey(idempotencyKey).map(PaymentPersistenceMapper::toDomain);
    }

    @Override
    public Optional<Payment> lockByAttemptProviderReference(String providerReference) {
        return repository.lockByAttemptProviderReference(providerReference).map(PaymentPersistenceMapper::toDomain);
    }

    @Override
    public Payment save(Payment payment) {
        PaymentJpaEntity existing = repository.findById(payment.getId().value()).orElse(null);
        if (existing == null) {
            try {
                PaymentJpaEntity created = PaymentPersistenceMapper.toNewEntity(payment);
                return PaymentPersistenceMapper.toDomain(repository.saveAndFlush(created));
            } catch (DataIntegrityViolationException ex) {
                throw new AppException(ErrorCode.IDEMPOTENCY_CONFLICT, "Duplicate payment idempotency key or reference");
            }
        }

        if (!Objects.equals(existing.getRowVersion(), payment.getRowVersion())) {
            throw new ObjectOptimisticLockingFailureException(PaymentJpaEntity.class, payment.getId().value());
        }

        PaymentPersistenceMapper.copyMutable(payment, existing);
        try {
            return PaymentPersistenceMapper.toDomain(repository.saveAndFlush(existing));
        } catch (DataIntegrityViolationException ex) {
            throw new AppException(ErrorCode.CONFLICT, "Payment persistence conflict");
        }
    }
}
