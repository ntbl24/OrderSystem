package com.abug.cart.domain.model;

import com.abug.cart.common.exception.AppException;
import com.abug.cart.common.exception.ErrorCode;
import com.abug.cart.domain.AddressType;
import com.abug.cart.domain.CartStatus;
import com.abug.cart.domain.valueobject.*;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public class Cart {
    public static final int MAX_ITEMS = 100;

    private final CartId id;
    private final UserId userId;
    private String email;
    private final String currencyCode;
    private CartStatus status;
    private long subtotal;
    private long discountTotal;
    private long shippingTotal;
    private long taxTotal;
    private long total;
    private OrderId orderId;
    private java.util.UUID checkoutOwnerId;
    private Instant expiresAt;
    private final Long rowVersion;
    private final List<CartItem> items = new ArrayList<>();
    private final List<CartAddress> addresses = new ArrayList<>();

    private Cart(CartId id, UserId userId, String email, String currencyCode, CartStatus status, Instant expiresAt, Long rowVersion) {
        this.id = Objects.requireNonNull(id, "CartId cannot be null");
        this.userId = userId;
        this.email = normalizeEmail(email);
        this.currencyCode = normalizeCurrency(currencyCode);
        this.status = Objects.requireNonNull(status, "CartStatus cannot be null");
        this.expiresAt = expiresAt;
        this.rowVersion = rowVersion;
        if (this.userId == null && this.email == null) {
            throw new AppException(ErrorCode.INVALID_INPUT, "Either userId or guest email is required");
        }
    }

    public static Cart createForUser(UserId userId, String currencyCode, Instant expiresAt) {
        Objects.requireNonNull(userId, "UserId cannot be null");
        return new Cart(CartId.generate(), userId, null, currencyCode, CartStatus.ACTIVE, expiresAt, null);
    }

    public static Cart createForGuest(String email, String currencyCode, Instant expiresAt) {
        if (email == null || email.isBlank()) {
            throw new AppException(ErrorCode.EMAIL_IS_REQUIRED);
        }
        return new Cart(CartId.generate(), null, email, currencyCode, CartStatus.ACTIVE, expiresAt, null);
    }

    public static Cart restore(
            CartId id,
            UserId userId,
            String email,
            String currencyCode,
            CartStatus status,
            long discountTotal,
            long shippingTotal,
            long taxTotal,
            OrderId orderId,
            Instant expiresAt,
            Long rowVersion,
            List<CartItem> items,
            List<CartAddress> addresses
    ) {
        Cart cart = new Cart(id, userId, email, currencyCode, status, expiresAt, rowVersion);
        cart.discountTotal = Math.max(0L, discountTotal);
        cart.shippingTotal = Math.max(0L, shippingTotal);
        cart.taxTotal = Math.max(0L, taxTotal);
        cart.orderId = orderId;
        if (items != null) {
            cart.items.addAll(items);
        }
        if (addresses != null) {
            cart.addresses.addAll(addresses);
        }
        cart.recalculateTotals();
        return cart;
    }

    public CartItem addItem(
            ProductId productId,
            VariantId variantId,
            String title,
            String sku,
            String thumbnail,
            Map<String, String> variantOptions,
            long unitPrice,
            int quantity,
            Instant now
    ) {
        requireMutable(now);
        CartItem.validateQuantity(quantity);

        for (int i = 0; i < items.size(); i++) {
            CartItem existing = items.get(i);
            if (existing.getVariantId().equals(variantId)) {
                int combined;
                try {
                    combined = Math.addExact(existing.getQuantity(), quantity);
                } catch (ArithmeticException ex) {
                    throw new AppException(ErrorCode.INVALID_INPUT, "Quantity overflow");
                }
                CartItem updated = existing
                        .withCatalogSnapshot(productId, title, sku, thumbnail, variantOptions, unitPrice)
                        .withQuantity(combined);
                items.set(i, updated);
                recalculateTotals();
                return updated;
            }
        }

        if (items.size() >= MAX_ITEMS) {
            throw new AppException(ErrorCode.INVALID_INPUT, "Too many cart items");
        }
        CartItem created = CartItem.create(productId, variantId, title, sku, thumbnail, variantOptions, unitPrice, quantity);
        items.add(created);
        recalculateTotals();
        return created;
    }

    public void updateItemQuantity(CartItemId itemId, int quantity, Instant now) {
        requireMutable(now);
        if (quantity < 0 || quantity > CartItem.MAX_QUANTITY) {
            throw new AppException(ErrorCode.INVALID_INPUT, "Invalid quantity");
        }
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).getId().equals(itemId)) {
                if (quantity == 0) {
                    items.remove(i);
                } else {
                    items.set(i, items.get(i).withQuantity(quantity));
                }
                recalculateTotals();
                return;
            }
        }
        throw new AppException(ErrorCode.CART_ITEM_NOT_FOUND);
    }

    public void removeItem(CartItemId itemId, Instant now) {
        updateItemQuantity(itemId, 0, now);
    }

    public void clearItems(Instant now) {
        requireMutable(now);
        items.clear();
        recalculateTotals();
    }

    public void setAddress(CartAddress address, Instant now) {
        requireMutable(now);
        Objects.requireNonNull(address, "Address cannot be null");
        addresses.removeIf(existing -> existing.addressType() == address.addressType());
        addresses.add(address);
    }

    public Optional<CartAddress> getShippingAddress() {
        return addresses.stream().filter(a -> a.addressType() == AddressType.SHIPPING).findFirst();
    }

    public Optional<CartAddress> getBillingAddress() {
        return addresses.stream().filter(a -> a.addressType() == AddressType.BILLING).findFirst();
    }

    public void refreshItemSnapshot(
            VariantId variantId,
            ProductId productId,
            String title,
            String sku,
            String thumbnail,
            Map<String, String> variantOptions,
            long unitPrice
    ) {
        if (status != CartStatus.ACTIVE) throw new AppException(ErrorCode.CART_LOCKED);
        for (int i = 0; i < items.size(); i++) {
            CartItem existing = items.get(i);
            if (existing.getVariantId().equals(variantId)) {
                items.set(i, existing.withCatalogSnapshot(productId, title, sku, thumbnail, variantOptions, unitPrice));
            }
        }
        recalculateTotals();
    }

    public void lockForCheckout(Instant now) {
        requireMutable(now);
        if (items.isEmpty()) {
            throw new AppException(ErrorCode.CART_EMPTY);
        }
        this.checkoutOwnerId = null;
        this.status = CartStatus.CHECKOUT_PENDING;
    }

    public void unlockFromCheckout() {
        requireUnowned();
        if (this.status == CartStatus.ACTIVE) {
            return;
        }
        if (this.status != CartStatus.CHECKOUT_PENDING) {
            throw new AppException(ErrorCode.CART_NOT_ACTIVE, "Only CHECKOUT_PENDING cart can be unlocked");
        }
        this.status = CartStatus.ACTIVE;
    }

    public void completeCheckout(OrderId orderId) {
        requireUnowned();
        Objects.requireNonNull(orderId, "OrderId cannot be null");
        if (this.status == CartStatus.COMPLETED && orderId.equals(this.orderId)) {
            return;
        }
        if (this.status != CartStatus.CHECKOUT_PENDING) {
            throw new AppException(ErrorCode.CART_NOT_ACTIVE, "Only CHECKOUT_PENDING cart can be completed");
        }
        this.orderId = orderId;
        this.status = CartStatus.COMPLETED;
    }

    public void markExpired() {
        requireUnowned();
        if (this.status == CartStatus.COMPLETED) {
            throw new AppException(ErrorCode.CART_NOT_ACTIVE, "Completed cart cannot expire");
        }
        this.status = CartStatus.EXPIRED;
    }

    public java.util.UUID getCheckoutOwnerId() { return checkoutOwnerId; }

    // Persistence restoration only; lifecycle changes must use owner-aware methods.
    public void restoreCheckoutOwner(java.util.UUID owner) { this.checkoutOwnerId = owner; }

    private void requireUnowned() {
        if (checkoutOwnerId != null) throw new AppException(ErrorCode.CART_LOCKED);
    }

    public void requireBuyer(java.util.UUID buyer) {
        if (buyer == null || userId == null || !buyer.equals(userId.value()))
            throw new AppException(ErrorCode.UNAUTHORIZED);
    }

    public void lockForCheckout(java.util.UUID owner, Instant now) {
        Objects.requireNonNull(owner);
        lockForCheckout(now);
        checkoutOwnerId = owner;
    }

    public void unlockFromCheckout(java.util.UUID owner, java.util.UUID buyer) {
        unlockFromCheckout(owner, buyer, null);
    }

    public void unlockFromCheckout(java.util.UUID owner, java.util.UUID buyer, OrderId cleanupOrder) {
        requireBuyer(buyer);
        Objects.requireNonNull(owner);
        if (status == CartStatus.ACTIVE && checkoutOwnerId == null) {
            checkoutOwnerId = owner;
            return;
        }
        if (!Objects.equals(owner, checkoutOwnerId) || owner == null)
            throw new AppException(ErrorCode.CART_LOCKED);
        if (status == CartStatus.ACTIVE) return;
        if (status == CartStatus.COMPLETED && cleanupOrder != null && cleanupOrder.equals(orderId)) {
            return;
        }
        if (status != CartStatus.CHECKOUT_PENDING) throw new AppException(ErrorCode.CART_NOT_ACTIVE);
        status = CartStatus.ACTIVE;
        // Retain the last owner as a cleanup tombstone until a new lock replaces it.
    }

    public void completeCheckout(java.util.UUID owner, java.util.UUID buyer, OrderId order) {
        requireBuyer(buyer);
        if (!Objects.equals(owner, checkoutOwnerId) || owner == null)
            throw new AppException(ErrorCode.CART_LOCKED);
        Objects.requireNonNull(order);
        if (status == CartStatus.COMPLETED && order.equals(orderId)) return;
        if (status != CartStatus.CHECKOUT_PENDING) throw new AppException(ErrorCode.CART_NOT_ACTIVE);
        orderId = order;
        status = CartStatus.COMPLETED;
    }

    public boolean isExpired(Instant now) {
        return expiresAt != null && !expiresAt.isAfter(now);
    }

    public void requireMutable(Instant now) {
        if (status == CartStatus.CHECKOUT_PENDING) {
            throw new AppException(ErrorCode.CART_LOCKED);
        }
        if (status != CartStatus.ACTIVE) {
            throw new AppException(ErrorCode.CART_NOT_ACTIVE);
        }
        if (isExpired(now)) {
            throw new AppException(ErrorCode.CART_EXPIRED);
        }
    }

    private void recalculateTotals() {
        long computedSubtotal = 0L;
        for (CartItem item : items) {
            computedSubtotal = Math.addExact(computedSubtotal, item.getSubtotal());
        }
        this.subtotal = computedSubtotal;
        long beforeDiscount = Math.addExact(Math.addExact(computedSubtotal, shippingTotal), taxTotal);
        this.total = Math.max(0L, beforeDiscount - discountTotal);
    }

    private static String normalizeEmail(String email) {
        if (email == null || email.isBlank()) {
            return null;
        }
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private static String normalizeCurrency(String currencyCode) {
        if (currencyCode == null || currencyCode.trim().length() != 3) {
            throw new AppException(ErrorCode.INVALID_INPUT, "Currency code must be 3-letter ISO code");
        }
        return currencyCode.trim().toUpperCase(Locale.ROOT);
    }

    public CartId getId() { return id; }
    public UserId getUserId() { return userId; }
    public String getEmail() { return email; }
    public String getCurrencyCode() { return currencyCode; }
    public CartStatus getStatus() { return status; }
    public long getSubtotal() { return subtotal; }
    public long getDiscountTotal() { return discountTotal; }
    public long getShippingTotal() { return shippingTotal; }
    public long getTaxTotal() { return taxTotal; }
    public long getTotal() { return total; }
    public OrderId getOrderId() { return orderId; }
    public Instant getExpiresAt() { return expiresAt; }
    public Long getRowVersion() { return rowVersion; }
    public List<CartItem> getItems() { return List.copyOf(items); }
    public List<CartAddress> getAddresses() { return List.copyOf(addresses); }
}
