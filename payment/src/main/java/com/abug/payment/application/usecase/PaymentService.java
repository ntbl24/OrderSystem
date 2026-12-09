package com.abug.payment.application.usecase;

import com.abug.payment.application.port.in.PaymentUseCase;
import com.abug.payment.application.port.out.CheckoutPaymentPort;
import com.abug.payment.application.port.out.CurrentUserPort;
import com.abug.payment.application.port.out.PaymentProvider;
import com.abug.payment.application.port.out.PaymentProvider.*;
import com.abug.payment.application.port.out.PaymentProvider.PaymentProviderResult.Outcome;
import com.abug.payment.application.port.out.PaymentRepository;
import com.abug.payment.common.exception.AppException;
import com.abug.payment.common.exception.ErrorCode;
import com.abug.payment.domain.*;
import com.abug.payment.domain.model.Payment;
import com.abug.payment.domain.model.PaymentAttempt;
import com.abug.payment.domain.model.PaymentTransaction;
import com.abug.payment.domain.model.Refund;
import com.abug.payment.domain.valueobject.PaymentId;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PaymentService implements PaymentUseCase {
    private static final long ATTEMPT_TTL_SECONDS = 900L;

    private final PaymentRepository payments;
    private final PaymentProviderRegistry providerRegistry;
    private final CurrentUserPort currentUser;
    private final Clock clock;
    private CheckoutPaymentPort checkout;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    public void setCheckout(CheckoutPaymentPort checkout) {
        this.checkout = checkout;
    }
    private void requireLegacyPayment(Payment payment) {
        if (checkout != null && checkout.owns(payment)) {
            throw new AppException(ErrorCode.CONFLICT, "Checkout-owned payment requires durable checkout commands");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Payment getForBuyer(PaymentId id) {
        UUID buyerId = currentUser.currentUserId();
        Payment payment = payments.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.PAYMENT_NOT_FOUND));
        if (payment.getUserId() == null || !payment.getUserId().value().equals(buyerId)) {
            throw new AppException(ErrorCode.PAYMENT_NOT_FOUND);
        }
        return payment;
    }

    @Override
    @Transactional
    public Payment createPaymentAndInitiate(CreatePaymentCommand command) {
        if (command.idempotencyKey() == null || command.idempotencyKey().isBlank()) {
            throw new AppException(ErrorCode.INVALID_INPUT, "Idempotency key is required");
        }
        String key = command.idempotencyKey().trim();

        var existingByKey = payments.findByAttemptIdempotencyKey(key);
        if (existingByKey.isPresent()) {
            Payment existing = existingByKey.get();
            requireLegacyPayment(existing);
            if (!existing.getOrderId().equals(command.orderId()) || !java.util.Objects.equals(existing.getUserId(), command.userId())
                    || existing.getAmount() != command.amount() || !existing.getCurrencyCode().equalsIgnoreCase(command.currencyCode())
                    || existing.findAttemptByIdempotencyKey(key).map(a -> !a.getProvider().equalsIgnoreCase(command.provider())).orElse(true)) {
                throw new AppException(ErrorCode.IDEMPOTENCY_CONFLICT);
            }
            return existing;
        }

        PaymentProvider provider = providerRegistry.resolve(command.provider());
        Instant now = clock.instant();

        Payment payment = payments.findByOrderId(command.orderId())
                .orElseGet(() -> Payment.create(command.orderId(), command.userId(), command.amount(), command.currencyCode(), now));

        requireLegacyPayment(payment);
        if (payment.getAmount() != command.amount() || !payment.getCurrencyCode().equalsIgnoreCase(command.currencyCode())) {
            throw new AppException(ErrorCode.CONFLICT, "Payment amount or currency mismatch for order");
        }

        String providerRef = UUID.randomUUID().toString().replace("-", "");
        Instant expiresAt = now.plusSeconds(ATTEMPT_TTL_SECONDS);
        PaymentInitiationResult init = provider.initiate(new PaymentInitiationCommand(
                providerRef,
                payment.getAmount(),
                payment.getCurrencyCode(),
                command.clientIp() == null ? "127.0.0.1" : command.clientIp(),
                now,
                expiresAt
        ));

        payment.addAttempt(
                provider.providerCode(),
                init.providerReference(),
                init.attemptStatus(),
                key,
                init.checkoutUrl(),
                init.expiresAt(),
                now
        );

        return payments.save(payment);
    }

    @Override
    @Transactional
    public Payment authorize(PaymentId id, String idempotencyKey) {
        Payment payment = payments.lockById(id)
                .orElseThrow(() -> new AppException(ErrorCode.PAYMENT_NOT_FOUND));
        requireLegacyPayment(payment);
        PaymentAttempt latest = latestAttempt(payment);
        PaymentProvider provider = providerRegistry.resolve(latest.getProvider());

        PaymentProviderResult result = provider.authorize(new AuthorizePaymentCommand(
                latest.getProviderReference(), payment.getAmount(), payment.getCurrencyCode(), idempotencyKey));
        Instant now = clock.instant();
        if (result.outcome() == Outcome.SUCCEEDED) {
            payment.recordAuthorized(latest.getId(), payment.getAmount(), result.providerTransactionId(), idempotencyKey, now);
        } else if (result.outcome() == Outcome.FAILED) {
            payment.recordFailed(latest.getId(), now);
        }
        return payments.save(payment);
    }

    @Override
    @Transactional
    public Payment capture(PaymentId id, long amount, String idempotencyKey) {
        Payment payment = payments.lockById(id)
                .orElseThrow(() -> new AppException(ErrorCode.PAYMENT_NOT_FOUND));
        requireLegacyPayment(payment);
        PaymentAttempt latest = latestAttempt(payment);
        PaymentProvider provider = providerRegistry.resolve(latest.getProvider());

        long captureAmount = amount > 0 ? amount : payment.getAmount();
        PaymentProviderResult result = provider.capture(new CapturePaymentCommand(
                latest.getProviderReference(), captureAmount, payment.getCurrencyCode(), idempotencyKey));
        Instant now = clock.instant();
        if (result.outcome() == Outcome.SUCCEEDED) {
            payment.recordCaptured(latest.getId(), captureAmount, result.providerTransactionId(), idempotencyKey, now);
        } else if (result.outcome() == Outcome.FAILED) {
            payment.recordFailed(latest.getId(), now);
        }
        return payments.save(payment);
    }

    @Override
    @Transactional
    public Payment cancel(PaymentId id, String idempotencyKey) {
        Payment payment = payments.lockById(id)
                .orElseThrow(() -> new AppException(ErrorCode.PAYMENT_NOT_FOUND));
        requireLegacyPayment(payment);
        if (!payment.getAttempts().isEmpty()) {
            PaymentAttempt latest = latestAttempt(payment);
            PaymentProvider provider = providerRegistry.resolve(latest.getProvider());
            if (latest.getStatus() == AttemptStatus.AUTHORIZED) {
                provider.cancel(new CancelPaymentCommand(latest.getProviderReference(), idempotencyKey));
            }
        }
        payment.cancel(idempotencyKey, clock.instant());
        return payments.save(payment);
    }

    @Override
    @Transactional
    public Payment refund(PaymentId id, long amount, String reason, String actor, String idempotencyKey) {
        Payment payment = payments.lockById(id)
                .orElseThrow(() -> new AppException(ErrorCode.PAYMENT_NOT_FOUND));
        requireLegacyPayment(payment);

        long refundAmount = amount > 0 ? amount : payment.getCapturedAmount() - payment.getRefundedAmount();
        if (refundAmount <= 0) {
            throw new AppException(ErrorCode.REFUND_EXCEEDS_CAPTURED);
        }

        PaymentTransaction captureTx = payment.getTransactions().stream()
                .filter(t -> t.transactionType() == TransactionType.CAPTURE && t.status() == TransactionStatus.SUCCEEDED)
                .findFirst()
                .orElseThrow(() -> new AppException(ErrorCode.CONFLICT, "No captured transaction found"));

        Instant now = clock.instant();
        Refund refund = payment.requestRefund(captureTx.id(), refundAmount, reason, idempotencyKey, now);
        if (refund.getStatus() == RefundStatus.SUCCEEDED) {
            return payment;
        }
        Payment persisted = payments.save(payment);

        PaymentAttempt attempt = persisted.getAttempts().stream()
                .filter(a -> a.getId().equals(captureTx.attemptId()))
                .findFirst()
                .orElseGet(() -> latestAttempt(persisted));
        PaymentProvider provider = providerRegistry.resolve(attempt.getProvider());

        PaymentProviderResult result = provider.refund(new RefundPaymentCommand(
                attempt.getProviderReference(),
                captureTx.providerTransactionId(),
                refundAmount,
                persisted.getCurrencyCode(),
                reason,
                actor,
                attempt.getCreatedAt(),
                idempotencyKey
        ));

        if (result.outcome() == Outcome.SUCCEEDED || result.outcome() == Outcome.REFUNDED) {
            persisted.confirmRefund(refund.getId(), result.providerRefundId(), clock.instant());
        } else if (result.outcome() == Outcome.FAILED) {
            persisted.failRefund(refund.getId(), clock.instant());
        }
        return payments.save(persisted);
    }

    @Override
    @Transactional
    public Payment recheck(PaymentId id) {
        Payment payment = payments.lockById(id)
                .orElseThrow(() -> new AppException(ErrorCode.PAYMENT_NOT_FOUND));
        requireLegacyPayment(payment);
        if (payment.getAttempts().isEmpty()) {
            return payment;
        }
        PaymentAttempt latest = latestAttempt(payment);
        if (latest.getProviderReference() == null) {
            return payment;
        }
        PaymentProvider provider = providerRegistry.resolve(latest.getProvider());
        PaymentProviderResult result = provider.retrieve(latest.getProviderReference(), latest.getCreatedAt());
        Instant now = clock.instant();
        switch (result.outcome()) {
            case SUCCEEDED -> payment.recordCaptured(
                    latest.getId(),
                    payment.getAmount(),
                    result.providerTransactionId(),
                    "recheck:" + latest.getId(),
                    now
            );
            case FAILED -> payment.recordFailed(latest.getId(), now);
            case REFUNDED -> payment.getRefunds().stream()
                    .filter(r -> r.getStatus() == RefundStatus.PENDING)
                    .findFirst()
                    .ifPresent(r -> payment.confirmRefund(r.getId(), result.providerRefundId(), now));
            default -> {
                // PENDING or UNKNOWN: retain state for later reconciliation
            }
        }
        return payments.save(payment);
    }

    private static PaymentAttempt latestAttempt(Payment payment) {
        if (payment.getAttempts().isEmpty()) {
            throw new AppException(ErrorCode.CONFLICT, "Payment has no attempts");
        }
        return payment.getAttempts().getLast();
    }
}
