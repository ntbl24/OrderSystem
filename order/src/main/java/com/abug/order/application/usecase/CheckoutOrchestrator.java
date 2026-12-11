package com.abug.order.application.usecase;

import com.abug.order.application.port.in.CheckoutCancellationUseCase;
import com.abug.order.application.port.in.CheckoutUseCase;
import com.abug.order.application.port.in.PlaceOrderUseCase;
import com.abug.order.application.port.out.*;
import com.abug.order.common.exception.AppException;
import com.abug.order.common.exception.ErrorCode;
import com.abug.order.domain.OrderStatus;
import com.abug.order.domain.ReservationStatus;
import com.abug.order.domain.TransactionType;
import com.abug.order.domain.model.CheckoutSaga;
import com.abug.order.domain.model.CheckoutSaga.State;
import com.abug.order.domain.model.CheckoutSaga.Step;
import com.abug.order.domain.model.Order;
import com.abug.order.domain.model.OrderTransaction;
import com.abug.order.domain.valueobject.*;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.util.*;

@Service
@RequiredArgsConstructor
public class CheckoutOrchestrator implements CheckoutUseCase, CheckoutCancellationUseCase {
    private static final int MAX_RETRIES = 12;
    private static final long RESERVATION_GRACE_SECONDS = 300L;

    private final CheckoutStore store;
    private final CheckoutCartPort carts;
    private final CheckoutMessages messages;
    private final CurrentUserPort user;
    private final OrderRepository orders;
    private final PlaceOrderUseCase placement;
    private final ObjectMapper json;
    private final Clock clock;

    @Override
    public View checkout(String key, Command c) {
        UserId buyer = user.currentUserId();
        if (buyer == null || buyer.value() == null) {
            throw new AppException(ErrorCode.UNAUTHENTICATED);
        }
        if (key == null || key.isBlank() || key.length() > 128 || c == null || c.cartId() == null
                || c.expectedVersion() == null || c.expectedVersion() < 0 || c.expectedTotal() <= 0
                || !"VND".equals(c.currencyCode())
                || (c.provider() != null && !Set.of("vnpay").contains(c.provider().toLowerCase(Locale.ROOT)))
                || (c.notes() != null && c.notes().length() > 1000)) {
            throw new AppException(ErrorCode.INVALID_INPUT, "Invalid checkout request; only VND is supported");
        }

        String trimmedKey = key.trim();
        String hash = fingerprint(c);
        Optional<CheckoutSaga> previous = store.findByKey(trimmedKey);
        if (previous.isPresent()) {
            return replay(previous.get(), buyer, hash);
        }

        CheckoutSaga saga = CheckoutSaga.start(
                buyer.value(), c.cartId().value(), trimmedKey, hash,
                c.expectedVersion(), c.expectedTotal(), c.currencyCode(), c.provider(), c.notes(),
                clock.instant()
        );
        try {
            store.create(saga);
        } catch (DataIntegrityViolationException ex) {
            // The failed creation transaction has ended; never reload in its aborted DB transaction.
            return store.findByKey(trimmedKey)
                    .map(s -> replay(s, buyer, hash))
                    .orElseThrow(() -> new AppException(ErrorCode.CONFLICT, "Cart already has a checkout"));
        }
        return view(saga);
    }

    @Override
    public View get(UUID id) {
        CheckoutSaga s = store.find(id).orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND));
        if (!Objects.equals(s.getBuyerId(), user.currentUserId().value())) {
            throw new AppException(ErrorCode.RESOURCE_NOT_FOUND);
        }
        return view(s);
    }

    @Override
    public boolean requestCancel(OrderId orderId) {
        Optional<CheckoutSaga> found = store.findByOrder(orderId.value());
        if (found.isEmpty()) {
            return false;
        }

        store.locked(found.get().getId(), s -> {
            s.requestCancel(clock.instant());
            if (s.getStep() == Step.RECHECK) {
                dispatch(s);
            }
            return null;
        });
        return true;
    }

    /** Called without a transaction; only the fenced checkpoints below open short transactions. */
    public void advance(CheckoutStore.Claim claim) {
        CheckoutSaga s = claim.saga();
        try {
            if (s.getStep() == Step.LOCK_CART) {
                var locked = carts.lock(
                        s.getId(), UserId.of(s.getBuyerId()), CartId.of(s.getCartId()),
                        s.getExpectedVersion(), s.getExpectedTotal(), s.getCurrencyCode()
                );
                store.fenced(claim, live -> {
                    acceptCart(live, locked);
                    return null;
                });
            } else {
                store.fenced(claim, live -> {
                    if (live.getRetries() >= MAX_RETRIES && live.getStep() != Step.AWAIT_PAYMENT) {
                        live.review("RETRY_LIMIT_UNKNOWN_OUTCOME", clock.instant());
                        return null;
                    }
                    if (live.getStep() == Step.AWAIT_PAYMENT) {
                        if (live.isCancelRequested() || !live.getDeadline().isAfter(clock.instant())) {
                            live.requestCancel(clock.instant());
                            dispatch(live);
                        } else {
                            live.scheduled(clock.instant(), 15);
                        }
                    } else {
                        dispatch(live);
                    }
                    return null;
                });
            }
        } catch (RuntimeException ex) {
            store.fenced(claim, live -> {
                if (live.getRetries() >= MAX_RETRIES) {
                    live.review("RETRY_LIMIT_UNKNOWN_OUTCOME", clock.instant());
                } else {
                    String code = s.getStep() == Step.LOCK_CART ? "CART_UNAVAILABLE" : "STEP_RETRY_REQUIRED";
                    live.failure(code, clock.instant());
                }
                return null;
            });
        }
    }

    /** Runs inside store.locked plus Inbox transaction, never performs remote I/O. */
    public void receive(UUID sagaId, UUID orderId, String type, String operationId, JsonNode p) {
        store.locked(sagaId, s -> {
            if (!Objects.equals(s.getOrderId(), orderId)) {
                throw new IllegalArgumentException("Order association mismatch");
            }
            if ("PaymentCaptured".equals(type)) {
                capture(s, p);
                return null;
            }
            if ("PaymentFailed".equals(type)) {
                handlePaymentFailed(s, p);
                return null;
            }
            if ("InventoryReservationExpired".equals(type)) {
                handleReservationExpired(s, p);
                return null;
            }
            // Ignore stale replies; their financial outcomes are handled independently above.
            if (!s.getOperationId().equals(operationId) || s.terminal()) {
                return null;
            }
            handleStepReply(s, type, p);
            return null;
        });
    }

    private View replay(CheckoutSaga s, UserId buyer, String hash) {
        if (!Objects.equals(s.getBuyerId(), buyer.value())) {
            throw new AppException(ErrorCode.RESOURCE_NOT_FOUND);
        }
        if (!s.getFingerprint().equals(hash)) {
            throw new AppException(ErrorCode.IDEMPOTENCY_CONFLICT);
        }
        return view(s);
    }

    private String fingerprint(Command c) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256")
                            .digest(json.writeValueAsString(c).getBytes(StandardCharsets.UTF_8))
            );
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private View view(CheckoutSaga s) {
        Order o = s.getOrderId() == null ? null : orders.findById(OrderId.of(s.getOrderId())).orElse(null);
        return new View(
                s.getId(),
                s.getOrderId(),
                s.getPaymentId(),
                s.getState().name(),
                s.getStep().name(),
                s.getCheckoutUrl(),
                s.getDeadline(),
                s.getError(),
                o == null ? null : o.getStatus().name(),
                o == null ? null : o.getPaymentStatus().name()
        );
    }

    private void acceptCart(CheckoutSaga s, CheckoutCartPort.LockedCart locked) {
        var c = locked.cart();
        if (!locked.accepted()) {
            s.compensate(locked.code(), clock.instant());
            dispatch(s);
            return;
        }
        if (s.isCancelRequested()) {
            s.compensate("CHECKOUT_CANCELED", clock.instant());
            dispatch(s);
            return;
        }
        if (c == null || !s.getCartId().equals(c.id()) || !s.getBuyerId().equals(c.userId())
                || !s.getCurrencyCode().equals(c.currencyCode()) || c.total() != s.getExpectedTotal()) {
            s.review("INVALID_CART_SNAPSHOT", clock.instant());
            return;
        }
        var addr = c.addresses().stream().filter(a -> "SHIPPING".equals(a.addressType())).findFirst();
        if (addr.isEmpty() || c.items() == null || c.items().isEmpty()) {
            s.compensate("SHIPPING_ADDRESS_OR_ITEMS_MISSING", clock.instant());
            dispatch(s);
            return;
        }
        var a = addr.get();
        var command = new PlaceOrderUseCase.CreateOrderFromSnapshotCommand(
                CartId.of(c.id()),
                "checkout:" + s.getId(),
                UserId.of(c.userId()),
                c.currencyCode(),
                c.items().stream().map(i -> new PlaceOrderUseCase.SnapshotItem(
                        ProductId.of(i.productId()),
                        VariantId.of(i.variantId()),
                        i.title(),
                        i.sku(),
                        i.thumbnail(),
                        i.variantOptions(),
                        i.unitPrice(),
                        i.quantity()
                )).toList(),
                new PlaceOrderUseCase.SnapshotAddress(
                        a.recipientName(), a.phone(), a.addressLine(),
                        a.ward(), a.district(), a.province(), a.countryCode()
                ),
                c.discountTotal(),
                c.shippingTotal(),
                c.taxTotal(),
                s.getProvider(),
                s.getNotes()
        );
        Order order = placement.placeFromSnapshot(command);
        order.awaitingReservation();
        orders.save(order);
        s.orderCreated(order.getId().value(), order.getExpiresAt(), clock.instant());
        dispatch(s);
    }

    private Order order(CheckoutSaga s) {
        return orders.lockById(OrderId.of(s.getOrderId())).orElseThrow();
    }

    private void dispatch(CheckoutSaga s) {
        if (s.terminal()) {
            return;
        }
        Object payload;
        String participant;
        String type;
        switch (s.getStep()) {
            case RESERVE -> {
                Order o = order(s);
                participant = "inventory";
                type = "ReserveInventory";
                payload = Map.of(
                        "referenceId", s.getOrderId().toString(),
                        "expiresAt", s.getDeadline().plusSeconds(RESERVATION_GRACE_SECONDS).toString(),
                        "lines", o.getItems().stream().map(i -> Map.of(
                                "targetId", i.getVariantId().toString(),
                                "quantity", i.getQuantity(),
                                "lineItemId", i.getId().toString()
                        )).toList()
                );
            }
            case CREATE_PAYMENT -> {
                if (!s.isPaymentRequested() && (s.isCancelRequested() || !s.getDeadline().isAfter(clock.instant()))) {
                    s.compensate("CHECKOUT_CANCELED", clock.instant());
                    dispatch(s);
                    return;
                }
                // Once initiation intent exists it may already have reached Payment. Resolve that
                // same operation before releasing stock, even after cancellation or the deadline.
                s.paymentRequested();
                Order o = order(s);
                participant = "payment";
                type = "CreatePayment";
                payload = Map.of(
                        "userId", s.getBuyerId(),
                        "amount", o.getTotal(),
                        "currencyCode", o.getCurrencyCode(),
                        "provider", s.getProvider(),
                        "clientIp", "127.0.0.1",
                        "expiresAt", s.getDeadline().toString()
                );
            }
            case COMPLETE_CART -> {
                participant = "cart";
                type = "CompleteCart";
                payload = cartPayload(s);
            }
            case UNLOCK_CART -> {
                participant = "cart";
                type = "UnlockCart";
                payload = cartPayload(s);
            }
            case RECHECK -> {
                participant = "payment";
                type = "RecheckPayment";
                payload = Map.of("paymentId", s.getPaymentId());
            }
            case CANCEL_PAYMENT -> {
                participant = "payment";
                type = "CancelPayment";
                payload = Map.of("paymentId", s.getPaymentId());
            }
            case RELEASE -> {
                participant = "inventory";
                type = "ReleaseInventory";
                payload = Map.of("referenceId", s.getOrderId().toString());
            }
            case FULFILL -> {
                participant = "inventory";
                type = "FulfillInventory";
                payload = Map.of(
                        "referenceId", s.getOrderId().toString(),
                        "reservations", json.readTree(s.getReservations())
                );
            }
            default -> {
                return;
            }
        }
        messages.command(s, participant, type, payload);
        s.scheduled(clock.instant(), Math.min(300, 5L << Math.min(s.getRetries(), 5)));
    }

    private Map<String, Object> cartPayload(CheckoutSaga s) {
        return Map.of("cartId", s.getCartId(), "buyerId", s.getBuyerId());
    }

    private void handlePaymentFailed(CheckoutSaga s, JsonNode p) {
        if (s.getPaymentId() != null && !s.getPaymentId().toString().equals(p.path("paymentId").asString())) {
            throw new IllegalArgumentException("Payment association mismatch");
        }
        if (!s.terminal() && !s.isPaid()) {
            s.requestCancel(clock.instant());
            if (s.getStep() == Step.RECHECK) {
                dispatch(s);
            }
        }
    }

    private void handleReservationExpired(CheckoutSaga s, JsonNode p) {
        if (!validReference(s, p)) {
            throw new IllegalArgumentException("Reservation reference mismatch");
        }
        if (s.isPaid()) {
            s.review("PAID_WITH_EXPIRED_HOLD", clock.instant());
        } else if (!s.terminal()) {
            s.requestCancel(clock.instant());
            if (s.getStep() == Step.RECHECK) {
                dispatch(s);
            }
        }
    }

    private void handleStepReply(CheckoutSaga s, String type, JsonNode p) {
        var now = clock.instant();
        switch (type) {
            case "InventoryReserved" -> {
                if (s.getStep() != Step.RESERVE || !validReference(s, p)) {
                    break;
                }
                JsonNode reservations = p.path("reservations");
                if (!reservations.isArray() || reservations.isEmpty()) {
                    throw new IllegalArgumentException("Missing reservations");
                }
                Order o = order(s);
                o.reservationHeld();
                orders.save(o);
                s.reserved(json.writeValueAsString(reservations), now);
                if (s.isCancelRequested()) {
                    s.compensate("CHECKOUT_CANCELED", now);
                }
                dispatch(s);
            }
            case "InventoryReservationRejected" -> {
                if (s.getStep() == Step.RESERVE) {
                    s.compensate(p.path("code").asString("RESERVE_REJECTED"), now);
                    dispatch(s);
                }
            }
            case "PaymentInitiated" -> {
                if (s.getStep() != Step.CREATE_PAYMENT) {
                    break;
                }
                UUID payment = UUID.fromString(p.path("paymentId").asString());
                if (s.getPaymentId() != null && !s.getPaymentId().equals(payment)) {
                    throw new IllegalArgumentException("Payment association mismatch");
                }
                s.initiated(payment, p.path("checkoutUrl").asString(), now);
                dispatch(s);
            }
            case "PaymentInitiationRejected" -> {
                if (s.getStep() == Step.CREATE_PAYMENT) {
                    s.compensate(p.path("code").asString("PAYMENT_REJECTED"), now);
                    dispatch(s);
                }
            }
            case "CartCompleted" -> {
                if (s.getStep() == Step.COMPLETE_CART) {
                    s.cartCompleted(now);
                    dispatch(s);
                }
            }
            case "CartUnlocked" -> {
                if (s.getStep() == Step.UNLOCK_CART) {
                    cancelOrder(s);
                    if (s.getState() != State.REQUIRES_REVIEW) {
                        s.failed(now);
                    }
                }
            }
            case "CartCommandRejected" -> s.review("CART_CLEANUP_REJECTED", now);
            case "InventoryReleased" -> {
                if (s.getStep() == Step.RELEASE && validReference(s, p)) {
                    Order o = order(s);
                    if (o.getReservationStatus() == ReservationStatus.HELD) {
                        o.transitionReservation(ReservationStatus.RELEASED);
                    }
                    orders.save(o);
                    s.released(now);
                    dispatch(s);
                }
            }
            case "InventoryFulfilled" -> {
                if (s.getStep() == Step.FULFILL && validReference(s, p) && s.isPaid()) {
                    Order o = order(s);
                    o.transitionReservation(ReservationStatus.CONSUMED);
                    o.confirm();
                    orders.save(o);
                    s.settled(now);
                }
            }
            case "InventoryFulfillmentRejected" -> s.review("CAPTURED_STOCK_SETTLEMENT_FAILED", now);
            case "PaymentStatusObserved", "PaymentCancellationObserved" -> observed(s, p, type);
            default -> { }
        }
    }

    private boolean validReference(CheckoutSaga s, JsonNode p) {
        return s.getOrderId().toString().equals(p.path("referenceId").asString());
    }

    private void capture(CheckoutSaga s, JsonNode p) {
        UUID payment = UUID.fromString(p.path("paymentId").asString());
        if (s.getPaymentId() != null && !s.getPaymentId().equals(payment)) {
            throw new IllegalArgumentException("Payment association mismatch");
        }
        Order o = order(s);
        if (!o.getCurrencyCode().equals(p.path("currencyCode").asString())
                || !p.path("amount").canConvertToLong()
                || p.path("amount").asLong() <= 0) {
            throw new IllegalArgumentException("Invalid captured amount");
        }
        UUID source = UUID.fromString(p.path("transactionId").asString());
        boolean added = o.recordTransaction(OrderTransaction.create(
                payment, TransactionType.CAPTURE, p.path("amount").asLong(),
                o.getCurrencyCode(), source.toString(), clock.instant()
        ));
        if (!added) {
            return;
        }
        orders.save(o);
        if (o.capturedAmount() > o.getTotal()) {
            s.review("EXCESS_CAPTURE_REQUIRES_REVIEW", clock.instant());
            return;
        }
        if (o.capturedAmount() == o.getTotal()) {
            s.capture(payment, clock.instant());
            dispatch(s);
        }
    }

    private void observed(CheckoutSaga s, JsonNode p, String type) {
        if (s.getPaymentId() == null
                || !s.getPaymentId().toString().equals(p.path("paymentId").asString())
                || !s.getCurrencyCode().equals(p.path("currencyCode").asString())) {
            throw new IllegalArgumentException("Invalid payment observation");
        }
        long captured = p.path("capturedAmount").asLong(-1);
        if (captured < 0) {
            throw new IllegalArgumentException("Missing captured total");
        }
        if (captured > 0) {
            // Capture events and query replies may arrive out of order. Never release on a positive total;
            // wait for source transaction identities rather than inventing a synthetic ledger entry.
            s.recheckLater(clock.instant());
            return;
        }
        String status = p.path("status").asString();
        // Both query and cancellation replies must establish nonpayment. Zero local captures
        // alone cannot prove that a provider request failed or that a redirect cannot complete.
        if (!Set.of("FAILED", "CANCELED", "EXPIRED").contains(status)) {
            s.recheckLater(clock.instant());
            return;
        }
        if ("PaymentStatusObserved".equals(type)) {
            s.move(Step.CANCEL_PAYMENT, clock.instant());
            dispatch(s);
        } else if (s.getStep() == Step.CANCEL_PAYMENT) {
            s.compensate("PAYMENT_CANCELED_OR_EXPIRED", clock.instant());
            dispatch(s);
        }
    }

    private void cancelOrder(CheckoutSaga s) {
        if (s.getOrderId() == null) {
            return;
        }
        Order o = order(s);
        if (o.capturedAmount() > 0) {
            s.review("LATE_PAYMENT_REQUIRES_REVIEW", clock.instant());
            return;
        }
        if (o.getStatus() == OrderStatus.PENDING) {
            if (!o.expire(clock.instant())) {
                o.cancel(s.getError(), clock.instant());
            }
            orders.save(o);
        }
    }
}
