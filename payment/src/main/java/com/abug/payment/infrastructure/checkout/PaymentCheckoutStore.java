package com.abug.payment.infrastructure.checkout;

import com.abug.payment.application.port.out.CheckoutPaymentPort;
import com.abug.payment.application.port.out.PaymentRepository;
import com.abug.payment.application.port.out.PaymentProvider.*;
import com.abug.payment.domain.*;
import com.abug.payment.domain.model.*;
import com.abug.payment.domain.valueobject.*;
import jakarta.persistence.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.time.Clock;
import java.time.Instant;
import java.util.*;

@Service
@Transactional
public class PaymentCheckoutStore implements CheckoutPaymentPort {
    private static final String KIND_INBOX = "INBOX";
    private static final String KIND_JOB = "JOB";
    private static final String KIND_OUTBOX = "OUTBOX";
    private static final String KIND_BINDING = "BINDING";
    private static final String KIND_QUARANTINE = "QUARANTINE";

    private static final String STATE_READY = "READY";
    private static final String STATE_DONE = "DONE";
    private static final String STATE_REQUIRES_REVIEW = "REQUIRES_REVIEW";

    private final EntityManager em;
    private final PaymentRepository payments;
    private final JsonMapper json;
    private final Clock clock;

    public PaymentCheckoutStore(EntityManager em, PaymentRepository payments, JsonMapper json, Clock clock) {
        this.em = em;
        this.payments = payments;
        this.json = json;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean owns(Payment p) {
        return em.find(CheckoutRecord.class, "payment:" + p.getId().value()) != null;
    }

    public void accept(String raw) {
        PaymentEnvelope e;
        try {
            if (raw == null || raw.length() > 32768) {
                throw new IllegalArgumentException();
            }
            e = json.readValue(raw, PaymentEnvelope.class);
            e.validateEnvelope();
        } catch (RuntimeException invalid) {
            quarantine("MALFORMED", raw);
            return;
        }

        CheckoutRecord receipt = em.find(CheckoutRecord.class, "in:" + e.messageId());
        if (receipt != null) {
            if (!json.readTree(receipt.body).equals(json.readTree(raw))) {
                quarantine("MESSAGE_ID_CONFLICT", raw);
            } else {
                replayReply(e.operationId());
            }
            return;
        }

        String fingerprint = json.writeValueAsString(Map.of(
                "type", e.type(),
                "sagaId", e.sagaId(),
                "orderId", e.orderId(),
                "payload", e.payload()
        ));
        CheckoutRecord op = em.find(CheckoutRecord.class, "op:" + e.operationId(), LockModeType.PESSIMISTIC_WRITE);
        if (op != null) {
            if (!json.readTree(op.fingerprint).equals(json.readTree(fingerprint))) {
                quarantine("OPERATION_CONFLICT", raw);
                return;
            }
            em.persist(new CheckoutRecord("in:" + e.messageId(), KIND_INBOX, raw));
            replayReply(e.operationId());
            return;
        }

        em.persist(new CheckoutRecord("in:" + e.messageId(), KIND_INBOX, raw));
        op = new CheckoutRecord("op:" + e.operationId(), KIND_JOB, raw);
        op.fingerprint = fingerprint;
        em.persist(op);

        try {
            e.validatePayload();
        } catch (RuntimeException invalid) {
            if ("CreatePayment".equals(e.type())) {
                reply(e, "PaymentInitiationRejected", Map.of("code", "INVALID_PAYMENT_INPUT"), "reply:" + e.operationId());
                op.state = STATE_DONE;
            } else {
                op.state = STATE_REQUIRES_REVIEW;
                op.reason = "INVALID_PAYMENT_INPUT";
            }
            quarantine("INVALID_PAYMENT_INPUT", raw);
            return;
        }

        if ("CreatePayment".equals(e.type())) {
            acceptCreatePayment(e, op, raw);
        } else {
            acceptExistingPaymentCommand(e, op);
        }
    }

    private void acceptCreatePayment(PaymentEnvelope e, CheckoutRecord op, String raw) {
        Instant expiresAt = Instant.parse(e.text("expiresAt"));
        if (!expiresAt.isAfter(clock.instant())) {
            reply(e, "PaymentInitiationRejected", Map.of("code", "DEADLINE_EXPIRED"), "reply:" + e.operationId());
            op.state = STATE_DONE;
            return;
        }
        // One saga/order binding survives retries with new operation or message IDs.
        CheckoutRecord binding = em.find(CheckoutRecord.class, "order:" + e.orderId(), LockModeType.PESSIMISTIC_WRITE);
        if (binding != null || payments.findByOrderId(new OrderId(e.orderId())).isPresent()) {
            reply(e, "PaymentInitiationRejected", Map.of("code", "ORDER_ALREADY_BOUND"), "reply:" + e.operationId());
            op.state = STATE_DONE;
            return;
        }

        Payment p = Payment.create(
                new OrderId(e.orderId()),
                new UserId(UUID.fromString(e.text("userId"))),
                e.payload().path("amount").asLong(),
                e.text("currencyCode"),
                clock.instant()
        );
        p.addAttempt(
                "vnpay",
                UUID.randomUUID().toString().replace("-", ""),
                AttemptStatus.CREATED,
                e.operationId(),
                null,
                expiresAt,
                clock.instant()
        );
        p = payments.save(p);
        op.paymentId = p.getId().value().toString();

        binding = new CheckoutRecord("order:" + e.orderId(), KIND_BINDING, raw);
        binding.paymentId = op.paymentId;
        em.persist(binding);

        CheckoutRecord byPayment = new CheckoutRecord("payment:" + op.paymentId, KIND_BINDING, raw);
        byPayment.paymentId = op.paymentId;
        em.persist(byPayment);
    }

    private void acceptExistingPaymentCommand(PaymentEnvelope e, CheckoutRecord op) {
        CheckoutRecord binding = em.find(CheckoutRecord.class, "order:" + e.orderId(), LockModeType.PESSIMISTIC_WRITE);
        if (binding == null
                || !e.text("paymentId").equals(binding.paymentId)
                || !json.readValue(binding.body, PaymentEnvelope.class).sagaId().equals(e.sagaId())) {
            op.state = STATE_REQUIRES_REVIEW;
            op.reason = "PAYMENT_ASSOCIATION_MISMATCH";
            return;
        }
        op.paymentId = binding.paymentId;
    }

    private void replayReply(String operationId) {
        CheckoutRecord reply = em.find(CheckoutRecord.class, "out:reply:" + operationId, LockModeType.PESSIMISTIC_WRITE);
        if (reply != null && STATE_DONE.equals(reply.state)) {
            reply.state = STATE_READY;
            reply.attempts = 0;
            reply.nextAt = clock.instant();
            reply.leaseToken = null;
            reply.leaseUntil = null;
        }
    }

    public void quarantine(String reason, String raw) {
        CheckoutRecord r = new CheckoutRecord(
                "q:" + UUID.randomUUID(),
                KIND_QUARANTINE,
                raw == null ? null : raw.substring(0, Math.min(raw.length(), 32768))
        );
        r.state = STATE_REQUIRES_REVIEW;
        r.reason = reason;
        em.persist(r);
    }

    public List<Claim> claim(String kind) {
        Instant now = clock.instant();
        List<CheckoutRecord> rows = em.createQuery(
                        "select r from CheckoutRecord r where r.kind=:kind and r.state='READY' "
                                + "and r.nextAt<=:now and (r.leaseUntil is null or r.leaseUntil<=:now) order by r.nextAt",
                        CheckoutRecord.class
                )
                .setParameter("kind", kind)
                .setParameter("now", now)
                .setMaxResults(1)
                .setLockMode(LockModeType.PESSIMISTIC_WRITE)
                .getResultList();
        List<Claim> result = new ArrayList<>();
        for (CheckoutRecord r : rows) {
            if (r.attempts >= 12) {
                r.state = STATE_REQUIRES_REVIEW;
                r.reason = "RETRY_BUDGET_EXHAUSTED";
                continue;
            }
            r.leaseToken = UUID.randomUUID().toString();
            r.leaseUntil = now.plusSeconds(120);
            r.attempts++;
            result.add(new Claim(r.id, r.leaseToken, r.body, r.paymentId));
        }
        return result;
    }

    public record Claim(String id, String token, String body, String paymentId) {}

    private CheckoutRecord fenced(Claim c) {
        CheckoutRecord r = em.find(CheckoutRecord.class, c.id(), LockModeType.PESSIMISTIC_WRITE);
        return r != null && STATE_READY.equals(r.state) && c.token().equals(r.leaseToken)
                && r.leaseUntil.isAfter(clock.instant()) ? r : null;
    }

    public void sent(Claim c) {
        CheckoutRecord r = fenced(c);
        if (r != null) {
            r.state = STATE_DONE;
        }
    }

    public void retry(Claim c) {
        CheckoutRecord r = fenced(c);
        if (r == null) {
            return;
        }
        r.leaseUntil = null;
        r.leaseToken = null;
        r.nextAt = clock.instant().plusSeconds(Math.min(300, 1L << Math.min(8, r.attempts)));
        r.reason = "DELIVERY_OR_PROVIDER_UNCERTAIN";
        if (r.attempts >= 12) {
            r.state = STATE_REQUIRES_REVIEW;
        }
    }

    @Transactional(readOnly = true)
    public Payment load(Claim c) {
        return payments.findById(new PaymentId(UUID.fromString(c.paymentId()))).orElseThrow();
    }

    public boolean stopExpiredInitiation(Claim c) {
        CheckoutRecord r = fenced(c);
        if (r == null) {
            return true;
        }
        Payment p = payments.lockById(new PaymentId(UUID.fromString(r.paymentId))).orElseThrow();
        PaymentEnvelope e = json.readValue(r.body, PaymentEnvelope.class);
        PaymentAttempt a = p.findAttemptByIdempotencyKey(e.operationId()).orElseThrow();
        // VNPay initiation only constructs a signed URL, with no external financial side effect.
        if (a.getCheckoutUrl() == null && p.getCapturedAmount() == 0
                && (!a.getExpiresAt().isAfter(clock.instant()) || p.getStatus() == PaymentStatus.CANCELED)) {
            String code = p.getStatus() == PaymentStatus.CANCELED
                    ? "LOCAL_CANCELED_BEFORE_INITIATION"
                    : "DEADLINE_EXPIRED";
            reply(e, "PaymentInitiationRejected", Map.of("code", code), "reply:" + e.operationId());
            r.state = STATE_DONE;
            return true;
        }
        return false;
    }

    public void initiated(Claim c, PaymentInitiationResult result) {
        CheckoutRecord r = fenced(c);
        if (r == null) {
            return;
        }
        PaymentEnvelope e = json.readValue(r.body, PaymentEnvelope.class);
        Payment p = payments.lockById(new PaymentId(UUID.fromString(r.paymentId))).orElseThrow();
        PaymentAttempt a = p.findAttemptByIdempotencyKey(e.operationId()).orElseThrow();
        if (!a.getProviderReference().equals(result.providerReference())
                || result.checkoutUrl() == null
                || !a.getExpiresAt().equals(result.expiresAt())) {
            throw new IllegalStateException("Incompatible provider initiation");
        }
        // A callback may have already captured while the provider call was in flight.
        AttemptStatus status = a.getStatus() == AttemptStatus.CREATED ? result.attemptStatus() : a.getStatus();
        a.updateInitiation(a.getProviderReference(), status, result.checkoutUrl(), a.getExpiresAt(), clock.instant());
        payments.save(p);
        reply(
                e,
                "PaymentInitiated",
                Map.of(
                        "paymentId", p.getId().value(),
                        "attemptId", a.getId(),
                        "checkoutUrl", result.checkoutUrl(),
                        "expiresAt", a.getExpiresAt()
                ),
                "reply:" + e.operationId()
        );
        r.state = STATE_DONE;
    }

    public void observed(Claim c, PaymentProviderResult result) {
        CheckoutRecord r = fenced(c);
        if (r == null) {
            return;
        }
        PaymentEnvelope e = json.readValue(r.body, PaymentEnvelope.class);
        Payment p = payments.lockById(new PaymentId(UUID.fromString(r.paymentId))).orElseThrow();
        PaymentAttempt a = p.getAttempts().getLast();
        if (result != null) {
            if ((result.outcome() == PaymentProviderResult.Outcome.SUCCEEDED
                    || result.outcome() == PaymentProviderResult.Outcome.FAILED)
                    && (result.verifiedAmount() == null
                    || result.verifiedAmount() != p.getAmount()
                    || !p.getCurrencyCode().equals(result.verifiedCurrency()))) {
                throw new IllegalStateException("Unverified query amount/currency");
            }
            switch (result.outcome()) {
                case SUCCEEDED -> {
                    if (result.providerTransactionId() == null || result.providerTransactionId().isBlank()) {
                        throw new IllegalStateException("Missing source transaction");
                    }
                    p.recordVerifiedCapture(
                            a.getId(),
                            p.getAmount(),
                            result.providerTransactionId(),
                            "provider:vnpay:" + result.providerTransactionId(),
                            clock.instant()
                    );
                }
                case FAILED -> {
                    p.recordFailed(a.getId(), clock.instant());
                    failed(p, a.getId(), "PROVIDER_FAILED");
                }
                default -> { }
            }
        }
        if ("CancelPayment".equals(e.type()) && p.getCapturedAmount() == 0 && p.getStatus() != PaymentStatus.REFUNDED) {
            p.cancel(e.operationId(), clock.instant());
        }
        p = payments.save(p);
        captures(p, e.operationId());
        String status = result == null
                ? "UNKNOWN"
                : (result.outcome() == PaymentProviderResult.Outcome.UNKNOWN
                        || result.outcome() == PaymentProviderResult.Outcome.PENDING
                        || result.outcome() == PaymentProviderResult.Outcome.REFUNDED)
                        ? result.outcome().name()
                        : p.getStatus().name();
        String replyType = "CancelPayment".equals(e.type())
                ? "PaymentCancellationObserved"
                : "PaymentStatusObserved";
        reply(
                e,
                replyType,
                Map.of(
                        "paymentId", p.getId().value(),
                        "status", status,
                        "capturedAmount", p.getCapturedAmount(),
                        "currencyCode", p.getCurrencyCode()
                ),
                "reply:" + e.operationId()
        );
        r.state = STATE_DONE;
    }

    /** Called within the webhook business transaction, regardless of Kafka worker enabling. */
    @Override
    public void captures(Payment p) {
        captures(p, null);
    }

    private void captures(Payment p, String observationOperation) {
        CheckoutRecord binding = em.find(CheckoutRecord.class, "payment:" + p.getId().value());
        if (binding == null) {
            return;
        }
        PaymentEnvelope origin = json.readValue(binding.body, PaymentEnvelope.class);
        for (PaymentTransaction tx : p.getTransactions()) {
            if (tx.transactionType() == TransactionType.CAPTURE && tx.status() == TransactionStatus.SUCCEEDED) {
                String identity = "capture:" + tx.id()
                        + (observationOperation == null ? "" : ":" + observationOperation);
                reply(
                        origin,
                        "PaymentCaptured",
                        Map.of(
                                "paymentId", p.getId().value(),
                                "transactionId", tx.id(),
                                "amount", tx.amount(),
                                "currencyCode", p.getCurrencyCode()
                        ),
                        identity
                );
            }
        }
        if (p.getStatus() == PaymentStatus.REQUIRES_REVIEW) {
            binding.state = STATE_REQUIRES_REVIEW;
            binding.reason = "LATE_OR_EXCESS_CAPTURE";
        }
    }

    @Override
    public void failed(Payment p, UUID attemptId, String code) {
        CheckoutRecord binding = em.find(CheckoutRecord.class, "payment:" + p.getId().value());
        if (binding == null) {
            return;
        }
        reply(
                json.readValue(binding.body, PaymentEnvelope.class),
                "PaymentFailed",
                Map.of("paymentId", p.getId().value(), "code", code),
                "failed:" + attemptId
        );
    }

    private void reply(PaymentEnvelope source, String type, Map<String, ?> payload, String identity) {
        String id = "out:" + identity;
        if (em.find(CheckoutRecord.class, id) != null) {
            return;
        }
        UUID messageId = UUID.nameUUIDFromBytes(id.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        PaymentEnvelope event = new PaymentEnvelope(
                messageId,
                1,
                type,
                "payment",
                source.sagaId(),
                source.orderId(),
                source.operationId(),
                clock.instant(),
                json.valueToTree(payload)
        );
        em.persist(new CheckoutRecord(id, KIND_OUTBOX, json.writeValueAsString(event)));
    }
}
