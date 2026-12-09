package com.abug.payment;

import com.abug.payment.application.port.out.PaymentProvider.*;
import com.abug.payment.application.port.out.PaymentRepository;
import com.abug.payment.domain.*;
import com.abug.payment.domain.model.*;
import com.abug.payment.infrastructure.checkout.*;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;
import java.time.*;
import java.util.*;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest
@Transactional
class PaymentCheckoutTest {
    @Autowired EntityManager em;
    @Autowired PaymentRepository payments;
    @Autowired JsonMapper json;
    PaymentCheckoutStore store;
    final Instant now = Instant.parse("2026-12-08T09:00:00Z");
    final UUID saga = UUID.fromString("10000000-0000-0000-0000-000000000001");
    final UUID order = UUID.fromString("20000000-0000-0000-0000-000000000001");
    @BeforeEach void setup() { store = new PaymentCheckoutStore(em, payments, json, Clock.fixed(now, ZoneOffset.UTC)); }
    PaymentEnvelope create() {
        return new PaymentEnvelope(UUID.randomUUID(), 1, "CreatePayment", "order", saga, order, saga + ":payment", now,
                json.valueToTree(Map.of("userId", "30000000-0000-0000-0000-000000000001", "amount", 250000,
                        "currencyCode", "VND", "provider", "vnpay", "clientIp", "127.0.0.1", "expiresAt", now.plusSeconds(900))));
    }
    void accept(PaymentEnvelope e) { store.accept(json.writeValueAsString(e)); }
    long count(String kind) { return em.createQuery("select count(r) from CheckoutRecord r where r.kind=:kind", Long.class).setParameter("kind", kind).getSingleResult(); }
    PaymentCheckoutStore.Claim prepare() { accept(create()); return store.claim("JOB").getFirst(); }
    void initiate(PaymentCheckoutStore.Claim c) {
        PaymentAttempt a = store.load(c).getAttempts().getFirst();
        store.initiated(c, new PaymentInitiationResult(AttemptStatus.REQUIRES_ACTION, a.getProviderReference(), "https://payment.example/checkout", a.getExpiresAt()));
    }
    @Test void persistsStableAttemptAndFullRequestBeforeProviderWork() {
        var c = prepare(); Payment p = store.load(c);
        assertThat(p.getAttempts()).hasSize(1);
        assertThat(p.getAttempts().getFirst().getProviderReference()).hasSize(32);
        assertThat(p.getAttempts().getFirst().getExpiresAt()).isEqualTo(now.plusSeconds(900));
        assertThat(p.getAttempts().getFirst().getCheckoutUrl()).isNull();
        assertThat(count("OUTBOX")).isZero();
        assertThat(store.claim("JOB")).isEmpty();
    }
    @Test void messageAndOperationReplaysDoNotCreateAnotherEffect() {
        PaymentEnvelope e = create(); accept(e); accept(e);
        accept(new PaymentEnvelope(UUID.randomUUID(), 1, e.type(), e.producer(), e.sagaId(), e.orderId(), e.operationId(), now, e.payload()));
        assertThat(count("JOB")).isEqualTo(1);
        assertThat(count("INBOX")).isEqualTo(2);
        assertThat(count("BINDING")).isEqualTo(2);
    }
    @Test void changedBuyerOrDeadlineUnderSameOperationIsQuarantined() {
        PaymentEnvelope e = create(); accept(e);
        var payload = json.createObjectNode(); payload.setAll((tools.jackson.databind.node.ObjectNode)e.payload());
        payload.put("expiresAt", now.plusSeconds(1200).toString());
        accept(new PaymentEnvelope(UUID.randomUUID(), 1, e.type(), e.producer(), saga, order, e.operationId(), now, payload));
        assertThat(count("QUARANTINE")).isEqualTo(1);
        assertThat(count("JOB")).isEqualTo(1);
    }
    @Test void malformedAndUnexpectedProducerRetainedWithoutBusinessEffects() {
        store.accept("{invalid");
        PaymentEnvelope e = create();
        accept(new PaymentEnvelope(e.messageId(), 1, e.type(), "inventory", saga, order, e.operationId(), now, e.payload()));
        assertThat(count("QUARANTINE")).isEqualTo(2);
        assertThat(count("JOB")).isZero();
    }
    @Test void staleFenceCannotMarkSentOrFinishProviderJob() {
        var c = prepare();
        var stale = new PaymentCheckoutStore.Claim(c.id(), "old-token", c.body(), c.paymentId());
        initiate(stale); store.sent(stale);
        assertThat(count("OUTBOX")).isZero();
        initiate(c);
        assertThat(count("OUTBOX")).isEqualTo(1);
    }
    @Test void lateCaptureIsPersistedAndEmittedOnceWithOriginalTransactionIdentity() {
        var c = prepare(); initiate(c);
        Payment p = store.load(c); p.cancel("cancel", now);
        assertThat(p.recordVerifiedCapture(p.getAttempts().getFirst().getId(), p.getAmount(), "987654321", "verified:987654321", now)).isTrue();
        p = payments.save(p); store.captures(p); store.captures(p);
        assertThat(p.getStatus()).isEqualTo(PaymentStatus.REQUIRES_REVIEW);
        assertThat(p.getCapturedAmount()).isEqualTo(250000);
        assertThat(count("OUTBOX")).isEqualTo(2);
        PaymentEnvelope capture = em.createQuery("select r from CheckoutRecord r where r.id like 'out:capture:%'", CheckoutRecord.class)
                .getResultStream().map(r -> json.readValue(r.body, PaymentEnvelope.class)).findFirst().orElseThrow();
        assertThat(capture.payload().path("transactionId").asText()).isEqualTo(p.getTransactions().getFirst().id().toString());
        assertThat(capture.operationId()).isEqualTo(saga + ":payment");
    }
    @Test void recheckReemitsSourceCaptureAlongsideSnapshotWithStableOperation() {
        var create = prepare(); initiate(create);
        Payment p = store.load(create);
        accept(new PaymentEnvelope(UUID.randomUUID(), 1, "RecheckPayment", "order", saga, order, saga + ":recheck:1", now,
                json.valueToTree(Map.of("paymentId", p.getId().value()))));
        var check = store.claim("JOB").getFirst();
        store.observed(check, new PaymentProviderResult(PaymentProviderResult.Outcome.SUCCEEDED, "7654321", null, "verified", p.getAmount(), "VND"));
        assertThat(store.load(check).getCapturedAmount()).isEqualTo(250000);
        assertThat(count("OUTBOX")).isEqualTo(3);
        store.observed(check, new PaymentProviderResult(PaymentProviderResult.Outcome.SUCCEEDED, "7654321", null, "verified", p.getAmount(), "VND"));
        assertThat(count("OUTBOX")).isEqualTo(3);
    }
    @Test void retryExhaustionRetainsUnknownWorkForReviewWithoutFalseFailureReply() {
        var c = prepare();
        CheckoutRecord r = em.find(CheckoutRecord.class, c.id()); r.attempts = 12;
        store.retry(c);
        assertThat(r.state).isEqualTo("REQUIRES_REVIEW");
        assertThat(store.load(c).getStatus()).isEqualTo(PaymentStatus.PENDING);
        assertThat(count("OUTBOX")).isZero();
    }
    @Test void expiredLeaseIsReclaimedAndOldWorkerCannotCheckpoint() {
        var old = prepare();
        CheckoutRecord row = em.find(CheckoutRecord.class, old.id());
        row.leaseUntil = now.minusSeconds(1);
        var replacement = store.claim("JOB").getFirst();
        assertThat(replacement.token()).isNotEqualTo(old.token());
        initiate(old);
        assertThat(count("OUTBOX")).isZero();
        initiate(replacement);
        assertThat(count("OUTBOX")).isEqualTo(1);
    }
    @Test void malformedMoneyIsDurablyRejectedWithoutCallingProvider() {
        PaymentEnvelope e = create();
        ((tools.jackson.databind.node.ObjectNode)e.payload()).put("amount", 1.5);
        accept(e);
        assertThat(store.claim("JOB")).isEmpty();
        assertThat(count("OUTBOX")).isEqualTo(1);
        assertThat(count("QUARANTINE")).isEqualTo(1);
        assertThat(count("BINDING")).isZero();
    }
    @Test void localCancellationIsNotRemoteRevocationAndCannotEraseSubsequentMoney() {
        var initial = prepare(); initiate(initial);
        Payment p = store.load(initial);
        accept(new PaymentEnvelope(UUID.randomUUID(), 1, "CancelPayment", "order", saga, order, saga + ":cancel", now,
                json.valueToTree(Map.of("paymentId", p.getId().value()))));
        var cancellation = store.claim("JOB").getFirst();
        store.observed(cancellation, null);
        p = store.load(cancellation);
        assertThat(p.getStatus()).isEqualTo(PaymentStatus.CANCELED);
        var responses = em.createQuery("select r from CheckoutRecord r where r.kind='OUTBOX'", CheckoutRecord.class).getResultList();
        assertThat(responses.stream().map(r -> json.readValue(r.body, PaymentEnvelope.class))
                .filter(e -> e.type().equals("PaymentCancellationObserved")).findFirst().orElseThrow()
                .payload().path("status").asText()).isEqualTo("UNKNOWN");
        p.recordVerifiedCapture(p.getAttempts().getFirst().getId(), 250000, "123456789", "provider:123456789", now);
        payments.save(p); store.captures(p);
        assertThat(p.getStatus()).isEqualTo(PaymentStatus.REQUIRES_REVIEW);
        assertThat(count("OUTBOX")).isEqualTo(3);
    }
    @Test void recheckReplaysPersistedCaptureEvenWhenOriginalCaptureAlreadyPublished() {
        var initial = prepare(); initiate(initial);
        Payment p = store.load(initial);
        p.recordVerifiedCapture(p.getAttempts().getFirst().getId(), 250000, "123456789", "provider:123456789", now);
        payments.save(p); store.captures(p);
        accept(new PaymentEnvelope(UUID.randomUUID(), 1, "RecheckPayment", "order", saga, order, saga + ":recheck:2", now,
                json.valueToTree(Map.of("paymentId", p.getId().value()))));
        var recheck = store.claim("JOB").getFirst();
        store.observed(recheck, new PaymentProviderResult(PaymentProviderResult.Outcome.UNKNOWN, null, null, "unavailable"));
        assertThat(count("OUTBOX")).isEqualTo(4);
        assertThat(em.createQuery("select count(r) from CheckoutRecord r where r.id like 'out:capture:%'", Long.class).getSingleResult()).isEqualTo(2);
        assertThat(store.load(recheck).getTransactions()).hasSize(1);
    }
    @Test void expiredDeadlineProducesDefinitiveRejectionWithoutAttempt() {
        PaymentEnvelope e = create();
        var payload = (tools.jackson.databind.node.ObjectNode)e.payload(); payload.put("expiresAt", now.toString());
        accept(e);
        assertThat(store.claim("JOB")).isEmpty();
        assertThat(count("OUTBOX")).isEqualTo(1);
        assertThat(count("BINDING")).isZero();
    }
}
