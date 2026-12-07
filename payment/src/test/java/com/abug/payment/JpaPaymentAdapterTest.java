package com.abug.payment;

import com.abug.payment.common.exception.AppException;
import com.abug.payment.common.exception.ErrorCode;
import com.abug.payment.domain.*;
import com.abug.payment.domain.model.Payment;
import com.abug.payment.domain.model.PaymentAttempt;
import com.abug.payment.domain.model.PaymentTransaction;
import com.abug.payment.domain.model.Refund;
import com.abug.payment.domain.valueobject.OrderId;
import com.abug.payment.domain.valueobject.UserId;
import com.abug.payment.infrastructure.persistence.JpaPaymentAdapter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@Import(JpaPaymentAdapter.class)
class JpaPaymentAdapterTest {
    @Autowired
    private JpaPaymentAdapter adapter;

    private final Instant now = Instant.parse("2026-12-06T09:00:00Z");

    @Test
    void saveAndReload_shouldPersistPaymentAttemptsTransactionsAndRefunds() {
        Payment payment = Payment.create(OrderId.generate(), UserId.generate(), 500_000L, "VND", now);
        PaymentAttempt attempt = payment.addAttempt("vnpay", "REF-1", AttemptStatus.REQUIRES_ACTION,
                "idem-att-1", "https://sandbox.vnpay/pay", now.plusSeconds(900), now);
        Payment saved = adapter.save(payment);

        saved.recordCaptured(attempt.getId(), 500_000L, "14567890", "idem-cap-1", now);
        PaymentTransaction capTx = saved.getTransactions().getFirst();
        Refund refund = saved.requestRefund(capTx.id(), 100_000L, "Partial refund", "idem-ref-1", now);
        saved.confirmRefund(refund.getId(), "VNP-REF-1", now);
        adapter.save(saved);

        Payment reloaded = adapter.findById(saved.getId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(PaymentStatus.PARTIALLY_REFUNDED);
        assertThat(reloaded.getCapturedAmount()).isEqualTo(500_000L);
        assertThat(reloaded.getRefundedAmount()).isEqualTo(100_000L);
        assertThat(reloaded.getAttempts()).hasSize(1);
        assertThat(reloaded.getTransactions()).hasSize(1);
        assertThat(reloaded.getRefunds()).hasSize(1);
    }

    @Test
    void save_whenDuplicateAttemptIdempotencyKey_shouldThrowIdempotencyConflict() {
        Payment p1 = Payment.create(OrderId.generate(), UserId.generate(), 100_000L, "VND", now);
        p1.addAttempt("vnpay", "REF-1", AttemptStatus.REQUIRES_ACTION, "dup-key", null, now.plusSeconds(900), now);
        adapter.save(p1);

        Payment p2 = Payment.create(OrderId.generate(), UserId.generate(), 100_000L, "VND", now);
        p2.addAttempt("vnpay", "REF-2", AttemptStatus.REQUIRES_ACTION, "dup-key", null, now.plusSeconds(900), now);

        assertThatThrownBy(() -> adapter.save(p2))
                .isInstanceOfSatisfying(AppException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.IDEMPOTENCY_CONFLICT));
    }

    @Test
    void save_whenStaleRowVersion_shouldThrowOptimisticLockingFailure() {
        Payment v1 = adapter.save(Payment.create(OrderId.generate(), UserId.generate(), 100_000L, "VND", now));
        Payment staleCopy = adapter.findById(v1.getId()).orElseThrow();

        v1.addAttempt("vnpay", "REF-1", AttemptStatus.REQUIRES_ACTION, "idem-1", null, now.plusSeconds(900), now.plusSeconds(1));
        adapter.save(v1);

        staleCopy.cancel("cancel-1", now.plusSeconds(2));
        assertThatThrownBy(() -> adapter.save(staleCopy))
                .isInstanceOf(ObjectOptimisticLockingFailureException.class);
    }
}

