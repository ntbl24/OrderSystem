package com.abug.order.usecase;

import com.abug.order.domain.model.CheckoutSaga;
import com.abug.order.domain.model.CheckoutSaga.*;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;
import static org.assertj.core.api.Assertions.*;

class CheckoutSagaTest {
    private final Instant now=Instant.parse("2026-12-08T10:00:00Z");
    private final UUID buyer=UUID.fromString("00000000-0000-0000-0000-000000000001");
    private final UUID cart=UUID.fromString("00000000-0000-0000-0000-000000000002");
    private final UUID order=UUID.fromString("00000000-0000-0000-0000-000000000003");
    private final UUID payment=UUID.fromString("00000000-0000-0000-0000-000000000004");
    private CheckoutSaga start() { return CheckoutSaga.start(buyer,cart,"checkout-request","hash",1,100000,"VND","vnpay",null,now); }
    private CheckoutSaga initiated() {
        var s=start();s.orderCreated(order,now.plusSeconds(900),now);s.reserved("[]",now);
        s.initiated(payment,"https://sandbox.vnpayment.vn/action",now);return s;
    }
    @Test void setupCompletion_shouldAwaitPaymentWithoutPretendingPaid() {
        var s=initiated();s.cartCompleted(now);
        assertThat(s.getState()).isEqualTo(State.COMPLETED);
        assertThat(s.getStep()).isEqualTo(Step.AWAIT_PAYMENT);
        assertThat(s.isPaid()).isFalse();assertThat(s.terminal()).isFalse();
    }
    @Test void captureBeforeCartReply_shouldWaitForCartBeforeFulfillment() {
        var s=initiated();s.capture(payment,now);
        assertThat(s.getStep()).isEqualTo(Step.COMPLETE_CART);
        s.cartCompleted(now);assertThat(s.getStep()).isEqualTo(Step.FULFILL);
    }
    @Test void cancellationDuringReserve_shouldResolveReserveOutcomeFirst() {
        var s=start();s.orderCreated(order,now.plusSeconds(900),now);s.requestCancel(now);
        assertThat(s.getStep()).isEqualTo(Step.RESERVE);
        assertThat(s.isCancelRequested()).isTrue();
    }
    @Test void compensationWithConfirmedHold_shouldReleaseBeforeUnlock() {
        var s=initiated();s.compensate("PAYMENT_REJECTED",now);
        assertThat(s.getStep()).isEqualTo(Step.RELEASE);
        s.released(now);assertThat(s.getStep()).isEqualTo(Step.UNLOCK_CART);
    }
    @Test void compensationWithoutHold_shouldNeverReleaseUnrelatedStock() {
        var s=start();s.compensate("PRICE_CHANGED",now);
        assertThat(s.getStep()).isEqualTo(Step.UNLOCK_CART);
        assertThat(s.isHeld()).isFalse();
    }
    @Test void lateCaptureAfterCancellation_shouldKeepFinancialObservationAndRequireReview() {
        var s=initiated();s.cartCompleted(now);s.requestCancel(now);s.released(now);s.failed(now);
        s.capture(payment,now.plusSeconds(901));
        assertThat(s.isPaid()).isTrue();assertThat(s.getState()).isEqualTo(State.REQUIRES_REVIEW);
        assertThat(s.getStep()).isEqualTo(Step.REVIEW);
    }
    @Test void retry_shouldPreserveOperationIdentity() {
        var s=initiated();String key=s.getOperationId();s.failure("BROKER_UNAVAILABLE",now);
        assertThat(s.getOperationId()).isEqualTo(key);
        assertThat(s.getNextAttemptAt()).isAfter(now);assertThat(s.getRetries()).isEqualTo(1);
    }
    @Test void newProviderObservation_shouldUseNewOperationRatherThanReplayStaleSnapshot() {
        var s=initiated();s.move(Step.RECHECK,now);String first=s.getOperationId();s.recheckLater(now);
        assertThat(s.getOperationId()).isNotEqualTo(first);
        assertThat(s.getStep()).isEqualTo(Step.RECHECK);
    }
    @Test void completedPaidSettlement_shouldStopRecovery() {
        var s=initiated();s.cartCompleted(now);s.capture(payment,now);s.settled(now);
        assertThat(s.getStep()).isEqualTo(Step.FINISHED);assertThat(s.terminal()).isTrue();
        assertThat(s.isHeld()).isFalse();
    }
    @Test void captureInReview_shouldRecordMoneyWithoutResumingFulfillment() {
        var s=initiated();s.cartCompleted(now);s.review("STOCK_REQUIRES_REVIEW",now);s.capture(payment,now);
        assertThat(s.isPaid()).isTrue();assertThat(s.getStep()).isEqualTo(Step.REVIEW);
        assertThat(s.getState()).isEqualTo(State.REQUIRES_REVIEW);
        assertThat(s.getError()).isEqualTo("STOCK_REQUIRES_REVIEW");
    }
    @Test void cancellationRecheck_shouldChangeStepAndOperationTogether() {
        var s=initiated();s.move(Step.CANCEL_PAYMENT,now);String previous=s.getOperationId();s.recheckLater(now);
        assertThat(s.getStep()).isEqualTo(Step.RECHECK);assertThat(s.getOperationId()).isNotEqualTo(previous);
    }
    @Test void snapshotSerialization_shouldRestorePrivateFieldsAndRetryIdentity() {
        var mapper=JsonMapper.builder().build();var s=initiated();s.failure("RETRY",now);
        var restored=mapper.readValue(mapper.writeValueAsString(s),CheckoutSaga.class);
        assertThat(restored.getId()).isEqualTo(s.getId());assertThat(restored.getOperationId()).isEqualTo(s.getOperationId());
        assertThat(restored.getNextAttemptAt()).isEqualTo(s.getNextAttemptAt());
        assertThat(restored.isHeld()).isTrue();assertThat(restored.getStep()).isEqualTo(Step.COMPLETE_CART);
    }
}
