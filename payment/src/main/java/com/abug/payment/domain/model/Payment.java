package com.abug.payment.domain.model;

import com.abug.payment.common.exception.AppException;
import com.abug.payment.common.exception.ErrorCode;
import com.abug.payment.domain.*;
import com.abug.payment.domain.valueobject.OrderId;
import com.abug.payment.domain.valueobject.PaymentId;
import com.abug.payment.domain.valueobject.UserId;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public final class Payment {
    private final PaymentId id;
    private final OrderId orderId;
    private final UserId userId;
    private final long amount;
    private final String currencyCode;
    private PaymentStatus status;
    private long capturedAmount;
    private long refundedAmount;
    private final Long rowVersion;
    private final Instant createdAt;
    private Instant updatedAt;
    private final List<PaymentAttempt> attempts;
    private final List<PaymentTransaction> transactions;
    private final List<Refund> refunds;

    private Payment(
            PaymentId id,
            OrderId orderId,
            UserId userId,
            long amount,
            String currencyCode,
            PaymentStatus status,
            long capturedAmount,
            long refundedAmount,
            Long rowVersion,
            Instant createdAt,
            Instant updatedAt,
            List<PaymentAttempt> attempts,
            List<PaymentTransaction> transactions,
            List<Refund> refunds
    ) {
        this.id = Objects.requireNonNull(id, "PaymentId cannot be null");
        this.orderId = Objects.requireNonNull(orderId, "OrderId cannot be null");
        this.userId = userId;
        if (amount <= 0) {
            throw new AppException(ErrorCode.INVALID_INPUT, "Payment amount must be positive");
        }
        this.amount = amount;
        if (currencyCode == null || currencyCode.trim().length() != 3) {
            throw new AppException(ErrorCode.INVALID_INPUT, "Currency code must be 3-letter ISO code");
        }
        this.currencyCode = currencyCode.trim().toUpperCase(Locale.ROOT);
        this.status = Objects.requireNonNull(status, "PaymentStatus cannot be null");
        this.capturedAmount = capturedAmount;
        this.refundedAmount = refundedAmount;
        this.rowVersion = rowVersion;
        this.createdAt = createdAt == null ? Instant.now() : createdAt;
        this.updatedAt = updatedAt == null ? this.createdAt : updatedAt;
        this.attempts = new ArrayList<>(attempts == null ? List.of() : attempts);
        this.transactions = new ArrayList<>(transactions == null ? List.of() : transactions);
        this.refunds = new ArrayList<>(refunds == null ? List.of() : refunds);
    }

    public static Payment create(OrderId orderId, UserId userId, long amount, String currencyCode, Instant now) {
        return new Payment(
                PaymentId.generate(),
                orderId,
                userId,
                amount,
                currencyCode,
                PaymentStatus.PENDING,
                0L,
                0L,
                null,
                now,
                now,
                List.of(),
                List.of(),
                List.of()
        );
    }

    public static Payment reconstitute(
            PaymentId id,
            OrderId orderId,
            UserId userId,
            long amount,
            String currencyCode,
            PaymentStatus status,
            long capturedAmount,
            long refundedAmount,
            Long rowVersion,
            Instant createdAt,
            Instant updatedAt,
            List<PaymentAttempt> attempts,
            List<PaymentTransaction> transactions,
            List<Refund> refunds
    ) {
        return new Payment(
                id,
                orderId,
                userId,
                amount,
                currencyCode,
                status,
                capturedAmount,
                refundedAmount,
                rowVersion,
                createdAt,
                updatedAt,
                attempts,
                transactions,
                refunds
        );
    }

    public PaymentAttempt addAttempt(
            String provider,
            String providerReference,
            AttemptStatus status,
            String idempotencyKey,
            String checkoutUrl,
            Instant expiresAt,
            Instant now
    ) {
        Optional<PaymentAttempt> existing = findAttemptByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            return existing.get();
        }
        if (this.status == PaymentStatus.PAID || this.status == PaymentStatus.REFUNDED || this.status == PaymentStatus.CANCELED) {
            throw new AppException(ErrorCode.CONFLICT, "Cannot create attempt for payment in status " + this.status);
        }
        PaymentAttempt attempt = PaymentAttempt.create(provider, providerReference, status, idempotencyKey, checkoutUrl, expiresAt, now);
        this.attempts.add(attempt);
        this.updatedAt = now;
        return attempt;
    }

    public boolean recordAuthorized(
            UUID attemptId,
            long authorizedAmount,
            String providerTransactionId,
            String idempotencyKey,
            Instant now
    ) {
        if (hasTransactionKey(idempotencyKey)) {
            return false;
        }
        if (this.status == PaymentStatus.CANCELED || this.status == PaymentStatus.REFUNDED) {
            throw new AppException(ErrorCode.CONFLICT, "Cannot authorize payment in status " + this.status);
        }
        this.transactions.add(PaymentTransaction.create(
                attemptId, TransactionType.AUTHORIZATION, authorizedAmount, providerTransactionId,
                TransactionStatus.SUCCEEDED, idempotencyKey, now));
        findAttempt(attemptId).ifPresent(a -> a.transitionTo(AttemptStatus.AUTHORIZED, now));
        if (this.status == PaymentStatus.PENDING || this.status == PaymentStatus.FAILED) {
            this.status = PaymentStatus.AUTHORIZED;
        }
        this.updatedAt = now;
        return true;
    }

    public boolean recordCaptured(
            UUID attemptId,
            long captureAmount,
            String providerTransactionId,
            String idempotencyKey,
            Instant now
    ) {
        if (hasTransactionKey(idempotencyKey)) {
            return false;
        }
        if (providerTransactionId != null && !providerTransactionId.isBlank()) {
            Optional<PaymentTransaction> duplicateProviderTx = this.transactions.stream()
                    .filter(t -> t.transactionType() == TransactionType.CAPTURE
                            && t.status() == TransactionStatus.SUCCEEDED
                            && providerTransactionId.equals(t.providerTransactionId()))
                    .findFirst();
            if (duplicateProviderTx.isPresent()) {
                return false;
            }
        }
        if (this.status == PaymentStatus.PAID && providerTransactionId != null) {
            throw new AppException(ErrorCode.CONFLICT, "Payment already PAID with a different transaction");
        }
        if (this.status == PaymentStatus.CANCELED || this.status == PaymentStatus.REFUNDED) {
            throw new AppException(ErrorCode.CONFLICT, "Cannot capture payment in status " + this.status);
        }
        long newCaptured = Math.addExact(this.capturedAmount, captureAmount);
        if (newCaptured > this.amount) {
            throw new AppException(ErrorCode.INVALID_INPUT, "Capture amount exceeds payment amount");
        }

        this.transactions.add(PaymentTransaction.create(
                attemptId, TransactionType.CAPTURE, captureAmount, providerTransactionId,
                TransactionStatus.SUCCEEDED, idempotencyKey, now));
        findAttempt(attemptId).ifPresent(a -> a.transitionTo(AttemptStatus.CAPTURED, now));
        recomputeTotalsAndStatus(now);
        return true;
    }

    /** Verified financial facts must survive local cancellation and excess/late money. */
    public boolean recordVerifiedCapture(UUID attemptId, long captureAmount, String providerTransactionId,
                                         String idempotencyKey, Instant now) {
        if (captureAmount <= 0 || providerTransactionId == null || providerTransactionId.isBlank()) {
            throw new AppException(ErrorCode.INVALID_INPUT, "Invalid verified capture");
        }
        if (hasTransactionKey(idempotencyKey) || transactions.stream().anyMatch(t ->
                t.transactionType() == TransactionType.CAPTURE && providerTransactionId.equals(t.providerTransactionId()))) return false;
        boolean review = status == PaymentStatus.CANCELED || status == PaymentStatus.REFUNDED
                || status == PaymentStatus.REQUIRES_REVIEW || Math.addExact(capturedAmount, captureAmount) > amount;
        transactions.add(PaymentTransaction.create(attemptId, TransactionType.CAPTURE, captureAmount,
                providerTransactionId, TransactionStatus.SUCCEEDED, idempotencyKey, now));
        findAttempt(attemptId).orElseThrow().transitionTo(AttemptStatus.CAPTURED, now);
        recomputeTotalsAndStatus(now);
        if (review) status = PaymentStatus.REQUIRES_REVIEW;
        return true;
    }

    public void recordFailed(UUID attemptId, Instant now) {
        findAttempt(attemptId).ifPresent(a -> {
            if (a.getStatus() != AttemptStatus.CAPTURED) {
                a.transitionTo(AttemptStatus.FAILED, now);
            }
        });
        // Never downgrade a confirmed payment.
        if (this.status == PaymentStatus.PENDING) {
            this.status = PaymentStatus.FAILED;
        }
        this.updatedAt = now;
    }

    public void cancel(String idempotencyKey, Instant now) {
        if (this.status == PaymentStatus.CANCELED) {
            return;
        }
        if (this.status != PaymentStatus.PENDING && this.status != PaymentStatus.AUTHORIZED && this.status != PaymentStatus.FAILED) {
            throw new AppException(ErrorCode.CONFLICT, "Cannot cancel payment in status " + this.status);
        }
        if (this.status == PaymentStatus.AUTHORIZED && !hasTransactionKey(idempotencyKey)) {
            this.transactions.add(PaymentTransaction.create(
                    null, TransactionType.VOID, this.amount, null,
                    TransactionStatus.SUCCEEDED, idempotencyKey, now));
        }
        this.attempts.stream()
                .filter(a -> a.getStatus() == AttemptStatus.CREATED || a.getStatus() == AttemptStatus.REQUIRES_ACTION
                        || a.getStatus() == AttemptStatus.PENDING || a.getStatus() == AttemptStatus.AUTHORIZED)
                .forEach(a -> a.transitionTo(AttemptStatus.CANCELED, now));
        this.status = PaymentStatus.CANCELED;
        this.updatedAt = now;
    }

    public Refund requestRefund(UUID captureTxId, long refundAmount, String reason, String idempotencyKey, Instant now) {
        Optional<Refund> existing = findRefundByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            return existing.get();
        }
        if (this.capturedAmount <= 0) {
            throw new AppException(ErrorCode.CONFLICT, "Only captured payments can be refunded");
        }
        long committedOrPending = this.refunds.stream()
                .filter(r -> r.getStatus() == RefundStatus.SUCCEEDED || r.getStatus() == RefundStatus.PENDING)
                .mapToLong(Refund::getAmount)
                .reduce(0L, Math::addExact);
        if (Math.addExact(committedOrPending, refundAmount) > this.capturedAmount) {
            throw new AppException(ErrorCode.REFUND_EXCEEDS_CAPTURED);
        }
        Refund refund = Refund.create(captureTxId, refundAmount, reason, idempotencyKey, now);
        this.refunds.add(refund);
        this.updatedAt = now;
        return refund;
    }

    public void confirmRefund(UUID refundId, String providerRefundId, Instant now) {
        Refund refund = this.refunds.stream()
                .filter(r -> r.getId().equals(refundId))
                .findFirst()
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Refund not found"));
        refund.markSucceeded(providerRefundId, now);
        recomputeTotalsAndStatus(now);
    }

    public void failRefund(UUID refundId, Instant now) {
        this.refunds.stream()
                .filter(r -> r.getId().equals(refundId))
                .findFirst()
                .ifPresent(r -> r.markFailed(now));
        this.updatedAt = now;
    }

    private void recomputeTotalsAndStatus(Instant now) {
        this.capturedAmount = this.transactions.stream()
                .filter(t -> t.transactionType() == TransactionType.CAPTURE && t.status() == TransactionStatus.SUCCEEDED)
                .mapToLong(PaymentTransaction::amount)
                .reduce(0L, Math::addExact);
        this.refundedAmount = this.refunds.stream()
                .filter(r -> r.getStatus() == RefundStatus.SUCCEEDED)
                .mapToLong(Refund::getAmount)
                .reduce(0L, Math::addExact);

        if (this.refundedAmount > 0) {
            this.status = this.refundedAmount >= this.capturedAmount
                    ? PaymentStatus.REFUNDED
                    : PaymentStatus.PARTIALLY_REFUNDED;
        } else if (this.capturedAmount >= this.amount) {
            this.status = PaymentStatus.PAID;
        } else if (this.capturedAmount > 0) {
            this.status = PaymentStatus.PARTIALLY_PAID;
        }
        this.updatedAt = now;
    }

    public Optional<PaymentAttempt> findAttemptByIdempotencyKey(String key) {
        return attempts.stream().filter(a -> a.getIdempotencyKey().equals(key)).findFirst();
    }

    public Optional<PaymentAttempt> findAttemptByProviderReference(String providerRef) {
        return attempts.stream().filter(a -> providerRef.equals(a.getProviderReference())).findFirst();
    }

    public Optional<Refund> findRefundByIdempotencyKey(String key) {
        return refunds.stream().filter(r -> r.getIdempotencyKey().equals(key)).findFirst();
    }

    private Optional<PaymentAttempt> findAttempt(UUID attemptId) {
        if (attemptId == null) {
            return Optional.empty();
        }
        return attempts.stream().filter(a -> a.getId().equals(attemptId)).findFirst();
    }

    private boolean hasTransactionKey(String idempotencyKey) {
        return transactions.stream().anyMatch(t -> t.idempotencyKey().equals(idempotencyKey));
    }

    public PaymentId getId() { return id; }
    public OrderId getOrderId() { return orderId; }
    public UserId getUserId() { return userId; }
    public long getAmount() { return amount; }
    public String getCurrencyCode() { return currencyCode; }
    public PaymentStatus getStatus() { return status; }
    public long getCapturedAmount() { return capturedAmount; }
    public long getRefundedAmount() { return refundedAmount; }
    public Long getRowVersion() { return rowVersion; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public List<PaymentAttempt> getAttempts() { return List.copyOf(attempts); }
    public List<PaymentTransaction> getTransactions() { return List.copyOf(transactions); }
    public List<Refund> getRefunds() { return List.copyOf(refunds); }
}
