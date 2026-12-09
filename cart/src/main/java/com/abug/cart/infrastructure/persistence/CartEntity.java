package com.abug.cart.infrastructure.persistence;

import com.abug.cart.domain.CartStatus;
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
        name = "cart",
        indexes = {
                @Index(name = "idx_cart_user_status", columnList = "user_id, status")
        },
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_cart_active_user", columnNames = {"active_user_id"})
        }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CartEntity {
    @Id
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "user_id")
    private UUID userId;

    /**
     * Populated with userId while status is ACTIVE or CHECKOUT_PENDING, and cleared on COMPLETED/EXPIRED.
     * Enforces at-most-one open cart per authenticated user at the database level.
     */
    @Column(name = "active_user_id")
    private UUID activeUserId;

    @Column(name = "email")
    private String email;

    @Column(name = "currency_code", nullable = false, length = 3)
    private String currencyCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private CartStatus status;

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

    @Column(name = "checkout_owner_id")
    private UUID checkoutOwnerId;

    void checkoutOwner(UUID owner) { this.checkoutOwnerId = owner; }

    @Column(name = "order_id")
    private UUID orderId;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Version
    @Column(name = "row_version", nullable = false)
    private Long rowVersion;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false, nullable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @OneToMany(mappedBy = "cart", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("createdAt ASC, id ASC")
    private List<CartItemEntity> items = new ArrayList<>();

    @OneToMany(mappedBy = "cart", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<CartAddressEntity> addresses = new ArrayList<>();

    CartEntity(
            UUID id,
            UUID userId,
            String email,
            String currencyCode,
            CartStatus status,
            long subtotal,
            long discountTotal,
            long shippingTotal,
            long taxTotal,
            long total,
            UUID orderId,
            Instant expiresAt
    ) {
        this.id = id;
        update(userId, email, currencyCode, status, subtotal, discountTotal, shippingTotal, taxTotal, total, orderId, expiresAt);
    }

    void update(
            UUID userId,
            String email,
            String currencyCode,
            CartStatus status,
            long subtotal,
            long discountTotal,
            long shippingTotal,
            long taxTotal,
            long total,
            UUID orderId,
            Instant expiresAt
    ) {
        this.userId = userId;
        this.email = email;
        this.currencyCode = currencyCode;
        this.status = status;
        this.activeUserId = (userId != null && (status == CartStatus.ACTIVE || status == CartStatus.CHECKOUT_PENDING))
                ? userId
                : null;
        this.subtotal = subtotal;
        this.discountTotal = discountTotal;
        this.shippingTotal = shippingTotal;
        this.taxTotal = taxTotal;
        this.total = total;
        this.orderId = orderId;
        this.expiresAt = expiresAt;
    }

    void replaceItems(List<CartItemEntity> newItems) {
        this.items.clear();
        for (CartItemEntity item : newItems) {
            item.attachTo(this);
            this.items.add(item);
        }
    }

    void replaceAddresses(List<CartAddressEntity> newAddresses) {
        this.addresses.clear();
        for (CartAddressEntity address : newAddresses) {
            address.attachTo(this);
            this.addresses.add(address);
        }
    }
}
