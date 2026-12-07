package com.abug.payment.infrastructure.persistence;

import com.abug.payment.domain.model.Payment;
import com.abug.payment.domain.model.PaymentAttempt;
import com.abug.payment.domain.model.PaymentTransaction;
import com.abug.payment.domain.model.Refund;
import com.abug.payment.domain.valueobject.OrderId;
import com.abug.payment.domain.valueobject.PaymentId;
import com.abug.payment.domain.valueobject.UserId;

public final class PaymentPersistenceMapper {
    private PaymentPersistenceMapper() {}

    public static Payment toDomain(PaymentJpaEntity entity) {
        return Payment.reconstitute(
                PaymentId.of(entity.getId()),
                OrderId.of(entity.getOrderId()),
                entity.getUserId() == null ? null : UserId.of(entity.getUserId()),
                entity.getAmount(),
                entity.getCurrencyCode(),
                entity.getStatus(),
                entity.getCapturedAmount(),
                entity.getRefundedAmount(),
                entity.getRowVersion(),
                entity.getCreatedAt(),
                entity.getUpdatedAt(),
                entity.getAttempts().stream().map(PaymentPersistenceMapper::toDomainAttempt).toList(),
                entity.getTransactions().stream().map(PaymentPersistenceMapper::toDomainTransaction).toList(),
                entity.getRefunds().stream().map(PaymentPersistenceMapper::toDomainRefund).toList()
        );
    }

    public static PaymentJpaEntity toNewEntity(Payment payment) {
        PaymentJpaEntity entity = new PaymentJpaEntity(
                payment.getId().value(),
                payment.getOrderId().value(),
                payment.getUserId() == null ? null : payment.getUserId().value(),
                payment.getAmount(),
                payment.getCurrencyCode(),
                payment.getStatus(),
                payment.getCapturedAmount(),
                payment.getRefundedAmount(),
                payment.getCreatedAt(),
                payment.getUpdatedAt()
        );
        copyChildren(payment, entity);
        return entity;
    }

    public static void copyMutable(Payment payment, PaymentJpaEntity entity) {
        entity.updateMutable(
                payment.getStatus(),
                payment.getCapturedAmount(),
                payment.getRefundedAmount(),
                payment.getUpdatedAt()
        );
        copyChildren(payment, entity);
    }

    private static void copyChildren(Payment payment, PaymentJpaEntity entity) {
        entity.syncAttempts(payment.getAttempts().stream().map(PaymentPersistenceMapper::toAttemptEntity).toList());
        entity.appendTransactions(payment.getTransactions().stream().map(PaymentPersistenceMapper::toTransactionEntity).toList());
        entity.syncRefunds(payment.getRefunds().stream().map(PaymentPersistenceMapper::toRefundEntity).toList());
    }

    private static PaymentAttempt toDomainAttempt(PaymentAttemptEntity e) {
        return new PaymentAttempt(
                e.getId(),
                e.getProvider(),
                e.getProviderReference(),
                e.getStatus(),
                e.getIdempotencyKey(),
                e.getCheckoutUrl(),
                e.getExpiresAt(),
                e.getCreatedAt(),
                e.getUpdatedAt()
        );
    }

    private static PaymentAttemptEntity toAttemptEntity(PaymentAttempt a) {
        return new PaymentAttemptEntity(
                a.getId(),
                a.getProvider(),
                a.getProviderReference(),
                a.getStatus(),
                a.getIdempotencyKey(),
                a.getCheckoutUrl(),
                a.getExpiresAt(),
                a.getCreatedAt(),
                a.getUpdatedAt()
        );
    }

    private static PaymentTransaction toDomainTransaction(PaymentTransactionEntity e) {
        return new PaymentTransaction(
                e.getId(),
                e.getAttemptId(),
                e.getTransactionType(),
                e.getAmount(),
                e.getProviderTransactionId(),
                e.getStatus(),
                e.getIdempotencyKey(),
                e.getCreatedAt()
        );
    }

    private static PaymentTransactionEntity toTransactionEntity(PaymentTransaction t) {
        return new PaymentTransactionEntity(
                t.id(),
                t.attemptId(),
                t.transactionType(),
                t.amount(),
                t.providerTransactionId(),
                t.status(),
                t.idempotencyKey(),
                t.createdAt()
        );
    }

    private static Refund toDomainRefund(RefundEntity e) {
        return new Refund(
                e.getId(),
                e.getTransactionId(),
                e.getAmount(),
                e.getReason(),
                e.getStatus(),
                e.getProviderRefundId(),
                e.getIdempotencyKey(),
                e.getCreatedAt(),
                e.getUpdatedAt()
        );
    }

    private static RefundEntity toRefundEntity(Refund r) {
        return new RefundEntity(
                r.getId(),
                r.getTransactionId(),
                r.getAmount(),
                r.getReason(),
                r.getStatus(),
                r.getProviderRefundId(),
                r.getIdempotencyKey(),
                r.getCreatedAt(),
                r.getUpdatedAt()
        );
    }
}
