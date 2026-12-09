package com.abug.order.domain.model;

import com.abug.order.common.exception.AppException;
import com.abug.order.common.exception.ErrorCode;
import com.abug.order.domain.*;
import com.abug.order.domain.valueobject.*;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public class Order {
    public static final int MAX_ITEMS = 100;

    private final OrderId id;
    private final OrderNumber orderNumber;
    private final UserId userId;
    private final CartId cartId;
    private final String idempotencyKey;
    private OrderStatus status;
    private PaymentStatus paymentStatus;
    private ReservationStatus reservationStatus;
    private final String currencyCode;
    private final long subtotal;
    private final long discountTotal;
    private final long shippingTotal;
    private final long taxTotal;
    private final long total;
    private final OrderAddress shippingAddress;
    private final String paymentMethod;
    private final String notes;
    private final Instant expiresAt;
    private final Instant placedAt;
    private Instant canceledAt;
    private String cancelReason;
    private PaymentId paymentId;
    private final PaymentId reviewPaymentId;
    private final Long rowVersion;
    private final List<OrderItem> items;
    private final List<OrderTransaction> transactions;

    private Order(
            OrderId id,
            OrderNumber orderNumber,
            UserId userId,
            CartId cartId,
            String idempotencyKey,
            OrderStatus status,
            PaymentStatus paymentStatus,
            ReservationStatus reservationStatus,
            String currencyCode,
            long discountTotal,
            long shippingTotal,
            long taxTotal,
            OrderAddress shippingAddress,
            String paymentMethod,
            String notes,
            Instant expiresAt,
            Instant placedAt,
            Instant canceledAt,
            String cancelReason,
            PaymentId paymentId,
            PaymentId reviewPaymentId,
            Long rowVersion,
            List<OrderItem> items,
            List<OrderTransaction> transactions
    ) {
        this.id = Objects.requireNonNull(id, "OrderId cannot be null");
        this.orderNumber = Objects.requireNonNull(orderNumber, "OrderNumber cannot be null");
        this.userId = userId;
        this.cartId = Objects.requireNonNull(cartId, "CartId cannot be null");
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new AppException(ErrorCode.INVALID_INPUT, "Idempotency key is required");
        }
        this.idempotencyKey = idempotencyKey.trim();
        this.status = Objects.requireNonNull(status, "OrderStatus cannot be null");
        this.paymentStatus = Objects.requireNonNull(paymentStatus, "PaymentStatus cannot be null");
        this.reservationStatus = Objects.requireNonNull(reservationStatus, "ReservationStatus cannot be null");
        this.currencyCode = normalizeCurrency(currencyCode);
        if (discountTotal < 0 || shippingTotal < 0 || taxTotal < 0) {
            throw new AppException(ErrorCode.INVALID_INPUT, "Totals cannot be negative");
        }
        this.discountTotal = discountTotal;
        this.shippingTotal = shippingTotal;
        this.taxTotal = taxTotal;
        this.shippingAddress = Objects.requireNonNull(shippingAddress, "Shipping address is required");
        this.paymentMethod = paymentMethod;
        this.notes = notes;
        this.expiresAt = expiresAt;
        this.placedAt = placedAt;
        this.canceledAt = canceledAt;
        this.cancelReason = cancelReason;
        this.paymentId = paymentId;
        this.reviewPaymentId = reviewPaymentId;
        this.rowVersion = rowVersion;
        if (items == null || items.isEmpty()) {
            throw new AppException(ErrorCode.INVALID_INPUT, "Order must contain at least one item");
        }
        if (items.size() > MAX_ITEMS) {
            throw new AppException(ErrorCode.INVALID_INPUT, "Too many order items");
        }
        this.items = List.copyOf(items);
        this.transactions = new ArrayList<>(transactions == null ? List.of() : transactions);

        long computedSubtotal = 0L;
        for (OrderItem item : this.items) {
            computedSubtotal = Math.addExact(computedSubtotal, item.getSubtotal());
        }
        this.subtotal = computedSubtotal;
        long beforeDiscount = Math.addExact(Math.addExact(computedSubtotal, shippingTotal), taxTotal);
        this.total = Math.max(0L, beforeDiscount - discountTotal);
    }

    public static Order createFromSnapshot(
            UserId userId,
            CartId cartId,
            String idempotencyKey,
            String currencyCode,
            List<OrderItem> items,
            OrderAddress shippingAddress,
            long discountTotal,
            long shippingTotal,
            long taxTotal,
            String paymentMethod,
            String notes,
            Instant now,
            long expirySeconds
    ) {
        OrderId orderId = OrderId.generate();
        return new Order(
                orderId,
                OrderNumber.fromOrderId(orderId),
                userId,
                cartId,
                idempotencyKey,
                OrderStatus.PENDING,
                PaymentStatus.UNPAID,
                ReservationStatus.HELD,
                currencyCode,
                discountTotal,
                shippingTotal,
                taxTotal,
                shippingAddress,
                paymentMethod,
                notes,
                now.plusSeconds(expirySeconds),
                now,
                null,
                null,
                null,
                null,
                null,
                items,
                List.of()
        );
    }

    public static Order reconstitute(
            OrderId id,
            OrderNumber orderNumber,
            UserId userId,
            CartId cartId,
            String idempotencyKey,
            OrderStatus status,
            PaymentStatus paymentStatus,
            ReservationStatus reservationStatus,
            String currencyCode,
            long discountTotal,
            long shippingTotal,
            long taxTotal,
            OrderAddress shippingAddress,
            String paymentMethod,
            String notes,
            Instant expiresAt,
            Instant placedAt,
            Instant canceledAt,
            String cancelReason,
            PaymentId paymentId,
            PaymentId reviewPaymentId,
            Long rowVersion,
            List<OrderItem> items,
            List<OrderTransaction> transactions
    ) {
        return new Order(
                id,
                orderNumber,
                userId,
                cartId,
                idempotencyKey,
                status,
                paymentStatus,
                reservationStatus,
                currencyCode,
                discountTotal,
                shippingTotal,
                taxTotal,
                shippingAddress,
                paymentMethod,
                notes,
                expiresAt,
                placedAt,
                canceledAt,
                cancelReason,
                paymentId,
                reviewPaymentId,
                rowVersion,
                items,
                transactions
        );
    }

    /** New saga Orders do not claim a hold until Inventory confirms it. */
    public void awaitingReservation() {
        if (this.status != OrderStatus.PENDING || this.reservationStatus != ReservationStatus.HELD)
            throw new AppException(ErrorCode.CONFLICT, "Cannot initialize reservation state");
        this.reservationStatus = ReservationStatus.NOT_RESERVED;
    }

    public void reservationHeld() {
        if (this.reservationStatus == ReservationStatus.HELD) return;
        if (this.reservationStatus != ReservationStatus.NOT_RESERVED)
            throw new AppException(ErrorCode.CONFLICT, "Reservation is no longer reservable");
        this.reservationStatus = ReservationStatus.HELD;
    }

    public void confirm() {
        if (this.status == OrderStatus.CONFIRMED) {
            return;
        }
        if (this.status != OrderStatus.PENDING) {
            throw new AppException(ErrorCode.INVALID_STATE_TRANSITION, "Only PENDING order can be confirmed");
        }
        this.status = OrderStatus.CONFIRMED;
    }

    public void startProcessing() {
        if (this.status == OrderStatus.PROCESSING) {
            return;
        }
        if (this.status != OrderStatus.CONFIRMED) {
            throw new AppException(ErrorCode.INVALID_STATE_TRANSITION, "Only CONFIRMED order can start processing");
        }
        this.status = OrderStatus.PROCESSING;
    }

    public void complete() {
        if (this.status == OrderStatus.COMPLETED) {
            return;
        }
        if (this.status != OrderStatus.PROCESSING && this.status != OrderStatus.CONFIRMED) {
            throw new AppException(ErrorCode.INVALID_STATE_TRANSITION, "Order cannot be completed from " + this.status);
        }
        this.status = OrderStatus.COMPLETED;
    }

    public void cancel(String reason, Instant now) {
        if (this.status == OrderStatus.CANCELED) {
            return;
        }
        if (this.status != OrderStatus.PENDING && this.status != OrderStatus.CONFIRMED) {
            throw new AppException(ErrorCode.CONFLICT, "Order cannot be canceled in status " + this.status);
        }
        this.status = OrderStatus.CANCELED;
        this.canceledAt = now;
        this.cancelReason = reason;
    }

    public boolean expire(Instant now) {
        if (this.status != OrderStatus.PENDING || this.expiresAt == null || this.expiresAt.isAfter(now)) {
            return false;
        }
        this.status = OrderStatus.EXPIRED;
        return true;
    }

    public boolean recordTransaction(OrderTransaction tx) {
        Objects.requireNonNull(tx, "Transaction cannot be null");
        if (!this.currencyCode.equals(tx.currencyCode())) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Transaction currency mismatch");
        }
        boolean duplicate = this.transactions.stream().anyMatch(existing ->
                existing.transactionType() == tx.transactionType()
                        && existing.referenceId().equals(tx.referenceId()));
        if (duplicate) {
            return false;
        }
        this.transactions.add(tx);
        if (this.paymentId == null) {
            this.paymentId = PaymentId.of(tx.paymentId());
        }
        recomputePaymentStatus();
        return true;
    }

    public long capturedAmount() {
        return transactions.stream()
                .filter(t -> t.transactionType() == TransactionType.CAPTURE)
                .mapToLong(OrderTransaction::amount)
                .reduce(0L, Math::addExact);
    }

    public long refundedAmount() {
        return transactions.stream()
                .filter(t -> t.transactionType() == TransactionType.REFUND)
                .mapToLong(OrderTransaction::amount)
                .reduce(0L, Math::addExact);
    }

    private void recomputePaymentStatus() {
        long captured = capturedAmount();
        long refunded = refundedAmount();
        if (refunded > 0) {
            this.paymentStatus = refunded >= captured ? PaymentStatus.REFUNDED : PaymentStatus.PARTIALLY_REFUNDED;
        } else if (captured >= this.total && this.total > 0) {
            this.paymentStatus = PaymentStatus.PAID;
        } else if (captured > 0) {
            this.paymentStatus = PaymentStatus.PARTIALLY_PAID;
        } else if (transactions.stream().anyMatch(t -> t.transactionType() == TransactionType.AUTHORIZATION)) {
            this.paymentStatus = PaymentStatus.AUTHORIZED;
        }
    }

    public boolean requiresReservationTransition(ReservationStatus target) {
        if (target.equals(reservationStatus)) {
            return false;
        }
        if (!((reservationStatus == ReservationStatus.HELD
                && (target == ReservationStatus.RELEASED || target == ReservationStatus.CONSUMED))
                || (reservationStatus == ReservationStatus.CONSUMED && target == ReservationStatus.RETURNED))) {
            throw new AppException(ErrorCode.INVALID_INPUT, "Invalid inventory transition");
        }
        return true;
    }

    public void transitionReservation(ReservationStatus target) {
        if (requiresReservationTransition(target)) {
            this.reservationStatus = target;
        }
    }

    private static String normalizeCurrency(String currencyCode) {
        if (currencyCode == null || currencyCode.trim().length() != 3) {
            throw new AppException(ErrorCode.INVALID_INPUT, "Currency code must be 3-letter ISO code");
        }
        return currencyCode.trim().toUpperCase(Locale.ROOT);
    }

    public OrderId getId() { return id; }
    public OrderNumber getOrderNumber() { return orderNumber; }
    public UserId getUserId() { return userId; }
    public CartId getCartId() { return cartId; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public OrderStatus getStatus() { return status; }
    public PaymentStatus getPaymentStatus() { return paymentStatus; }
    public ReservationStatus getReservationStatus() { return reservationStatus; }
    public String getCurrencyCode() { return currencyCode; }
    public long getSubtotal() { return subtotal; }
    public long getDiscountTotal() { return discountTotal; }
    public long getShippingTotal() { return shippingTotal; }
    public long getTaxTotal() { return taxTotal; }
    public long getTotal() { return total; }
    public OrderAddress getShippingAddress() { return shippingAddress; }
    public String getPaymentMethod() { return paymentMethod; }
    public String getNotes() { return notes; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getPlacedAt() { return placedAt; }
    public Instant getCanceledAt() { return canceledAt; }
    public String getCancelReason() { return cancelReason; }
    public PaymentId getPaymentId() { return paymentId; }
    public PaymentId getReviewPaymentId() { return reviewPaymentId; }
    public Long getRowVersion() { return rowVersion; }
    public List<OrderItem> getItems() { return items; }
    public List<OrderTransaction> getTransactions() { return List.copyOf(transactions); }
}
