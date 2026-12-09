package com.abug.order.domain.model;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

/** Durable checkout intent. Setup completion is deliberately separate from payment settlement. */
@Getter
@JsonAutoDetect(
        fieldVisibility = Visibility.ANY,
        getterVisibility = Visibility.NONE,
        isGetterVisibility = Visibility.NONE
)
@NoArgsConstructor
public final class CheckoutSaga {
    public enum Step {
        LOCK_CART, RESERVE, CREATE_PAYMENT, COMPLETE_CART, AWAIT_PAYMENT,
        FULFILL, RECHECK, CANCEL_PAYMENT, RELEASE, UNLOCK_CART, FINISHED, REVIEW
    }

    public enum State {
        RUNNING, COMPLETED, COMPENSATING, FAILED, REQUIRES_REVIEW
    }

    private UUID id;
    private UUID buyerId;
    private UUID cartId;
    private String key;
    private String fingerprint;
    private long expectedVersion;
    private long expectedTotal;
    private String currencyCode;
    private String provider;
    private String notes;
    private UUID orderId;
    private UUID paymentId;
    private String checkoutUrl;
    private String reservations;
    private State state;
    private Step step;
    private String error;
    private Instant deadline;
    private Instant updatedAt;
    private Instant nextAttemptAt;
    private int retries;
    private String operationId;
    private boolean cancelRequested;
    private boolean paid;
    private boolean held;
    private boolean cartCompleted;
    private boolean paymentRequested;
    private long observationSequence;

    public static CheckoutSaga start(
            UUID buyer,
            UUID cart,
            String key,
            String fingerprint,
            long version,
            long total,
            String currency,
            String provider,
            String notes,
            Instant now
    ) {
        CheckoutSaga s = new CheckoutSaga();
        s.id = UUID.randomUUID();
        s.buyerId = buyer;
        s.cartId = cart;
        s.key = key;
        s.fingerprint = fingerprint;
        s.expectedVersion = version;
        s.expectedTotal = total;
        s.currencyCode = currency;
        s.provider = provider;
        s.notes = notes;
        s.state = State.RUNNING;
        s.move(Step.LOCK_CART, now);
        return s;
    }

    public void paymentRequested() {
        paymentRequested = true;
    }

    public void recheckLater(Instant now) {
        step = Step.RECHECK;
        observationSequence++;
        operationId = id + ":RECHECK:" + observationSequence;
        failure("PAYMENT_OUTCOME_UNKNOWN", now);
    }

    public void move(Step target, Instant now) {
        this.step = target;
        this.updatedAt = now;
        this.nextAttemptAt = now;
        this.retries = 0;
        this.operationId = id + ":" + target.name();
    }

    public void orderCreated(UUID order, Instant expiresAt, Instant now) {
        orderId = order;
        deadline = expiresAt;
        move(Step.RESERVE, now);
    }

    public void reserved(String reservations, Instant now) {
        this.reservations = reservations;
        held = true;
        move(Step.CREATE_PAYMENT, now);
    }

    public void initiated(UUID payment, String url, Instant now) {
        paymentId = payment;
        checkoutUrl = url;
        move(Step.COMPLETE_CART, now);
    }

    public void cartCompleted(Instant now) {
        cartCompleted = true;
        if (cancelRequested) {
            move(Step.RECHECK, now);
            return;
        }
        state = State.COMPLETED;
        move(paid ? Step.FULFILL : Step.AWAIT_PAYMENT, now);
    }

    public void capture(UUID payment, Instant now) {
        paymentId = payment;
        paid = true;
        if (state == State.REQUIRES_REVIEW || step == Step.REVIEW) {
            return;
        }
        if (cancelRequested || !held || step == Step.FINISHED || state == State.FAILED) {
            review("PAYMENT_REQUIRES_REVIEW", now);
            return;
        }
        if (cartCompleted) {
            move(Step.FULFILL, now);
        }
    }

    public void requestCancel(Instant now) {
        cancelRequested = true;
        if (paid) {
            review("CANCEL_AFTER_CAPTURE", now);
            return;
        }
        // Resolve pending reserve/create first: their outcomes may still be in flight.
        if (step == Step.AWAIT_PAYMENT) {
            move(Step.RECHECK, now);
        }
    }

    public void compensate(String code, Instant now) {
        if (paid) {
            review(code, now);
            return;
        }
        cancelRequested = true;
        state = State.COMPENSATING;
        error = code;
        move(held ? Step.RELEASE : Step.UNLOCK_CART, now);
    }

    public void released(Instant now) {
        held = false;
        move(Step.UNLOCK_CART, now);
    }

    public void failed(Instant now) {
        state = State.FAILED;
        move(Step.FINISHED, now);
    }

    public void settled(Instant now) {
        held = false;
        state = State.COMPLETED;
        move(Step.FINISHED, now);
    }

    public void review(String code, Instant now) {
        state = State.REQUIRES_REVIEW;
        error = code;
        move(Step.REVIEW, now);
    }

    public void scheduled(Instant now, long delaySeconds) {
        retries++;
        updatedAt = now;
        nextAttemptAt = now.plusSeconds(delaySeconds);
    }

    public void failure(String code, Instant now) {
        error = code;
        scheduled(now, Math.min(300, 1L << Math.min(retries + 1, 8)));
    }

    public boolean terminal() {
        return step == Step.FINISHED || step == Step.REVIEW;
    }
}
