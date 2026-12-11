package com.abug.order.infrastructure.persistence.entity;

import com.abug.order.domain.OrderStatus;
import com.abug.order.domain.PaymentStatus;
import com.abug.order.domain.ReservationStatus;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(
        name = "orders",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_orders_order_number", columnNames = {"order_number"}),
                @UniqueConstraint(name = "uq_orders_cart_id", columnNames = {"cart_id"}),
                @UniqueConstraint(name = "uq_orders_idempotency_key", columnNames = {"idempotency_key"})
        },
        indexes = {
                @Index(name = "idx_orders_user_created", columnList = "user_id, created_at"),
                @Index(name = "idx_orders_status_expires", columnList = "status, expires_at")
        }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class OrderEntity {
    @Id
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "order_number", nullable = false, length = 64)
    private String orderNumber;

    @Column(name = "user_id")
    private UUID userId;

    @Column(name = "cart_id", nullable = false)
    private UUID cartId;

    @Column(name = "idempotency_key", nullable = false, length = 128)
    private String idempotencyKey;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private OrderStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_status", nullable = false, length = 32)
    private PaymentStatus paymentStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "reservation_status", nullable = false, length = 32)
    private ReservationStatus reservationStatus;

    @Column(name = "currency_code", nullable = false, length = 3)
    private String currencyCode;

    @Column(name = "subtotal", nullable = false)
    private long subtotal;

    @Column(name = "discount_total", nullable = false)
    private long discountTotal;

    @Column(name = "shipping_total", nullable = false)
    private long shippingTotal;

    @Column(name = "tax_total", nullable = false)
    private long taxTotal;

    @Column(name = "total", nullable = false)
    private long total;

    @Column(name = "payment_method", length = 64)
    private String paymentMethod;

    @Column(name = "notes", length = 2000)
    private String notes;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Column(name = "placed_at")
    private Instant placedAt;

    @Column(name = "canceled_at")
    private Instant canceledAt;

    @Column(name = "cancel_reason", length = 500)
    private String cancelReason;

    @Column(name = "payment_id")
    private UUID paymentId;

    @Column(name = "review_payment_id")
    private UUID reviewPaymentId;

    @Version
    @Column(name = "row_version", nullable = false)
    private Long rowVersion;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false, nullable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("createdAt ASC, id ASC")
    private List<OrderItemEntity> items = new ArrayList<>();

    @OneToOne(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    private OrderAddressEntity shippingAddress;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL)
    @OrderBy("createdAt ASC, id ASC")
    private List<OrderTransactionEntity> transactions = new ArrayList<>();

    public OrderEntity(
            UUID id,
            String orderNumber,
            UUID userId,
            UUID cartId,
            String idempotencyKey,
            OrderStatus status,
            PaymentStatus paymentStatus,
            ReservationStatus reservationStatus,
            String currencyCode,
            long subtotal,
            long discountTotal,
            long shippingTotal,
            long taxTotal,
            long total,
            String paymentMethod,
            String notes,
            Instant expiresAt,
            Instant placedAt,
            Instant canceledAt,
            String cancelReason,
            UUID paymentId,
            UUID reviewPaymentId
    ) {
        this.id = id;
        this.orderNumber = orderNumber;
        this.userId = userId;
        this.cartId = cartId;
        this.idempotencyKey = idempotencyKey;
        this.currencyCode = currencyCode;
        this.subtotal = subtotal;
        this.discountTotal = discountTotal;
        this.shippingTotal = shippingTotal;
        this.taxTotal = taxTotal;
        this.total = total;
        this.paymentMethod = paymentMethod;
        this.notes = notes;
        this.expiresAt = expiresAt;
        this.placedAt = placedAt;
        updateMutableState(status, paymentStatus, reservationStatus, canceledAt, cancelReason, paymentId, reviewPaymentId);
    }

    public void updateMutableState(
            OrderStatus status,
            PaymentStatus paymentStatus,
            ReservationStatus reservationStatus,
            Instant canceledAt,
            String cancelReason,
            UUID paymentId,
            UUID reviewPaymentId
    ) {
        this.status = status;
        this.paymentStatus = paymentStatus;
        this.reservationStatus = reservationStatus;
        this.canceledAt = canceledAt;
        this.cancelReason = cancelReason;
        this.paymentId = paymentId;
        this.reviewPaymentId = reviewPaymentId;
    }

    public void setInitialItems(List<OrderItemEntity> newItems) {
        this.items.clear();
        for (OrderItemEntity item : newItems) {
            item.attachTo(this);
            this.items.add(item);
        }
    }

    public void setInitialShippingAddress(OrderAddressEntity address) {
        if (address != null) {
            address.attachTo(this);
        }
        this.shippingAddress = address;
    }

    public void appendNewTransactions(List<OrderTransactionEntity> candidateTransactions) {
        var existingIds = this.transactions.stream().map(OrderTransactionEntity::getId).collect(java.util.stream.Collectors.toSet());
        for (OrderTransactionEntity tx : candidateTransactions) {
            if (!existingIds.contains(tx.getId())) {
                tx.attachTo(this);
                this.transactions.add(tx);
            }
        }
    }
}
