package com.abug.order.domain.model;

import com.abug.order.common.exception.AppException;
import com.abug.order.common.exception.ErrorCode;
import com.abug.order.domain.valueobject.ProductId;
import com.abug.order.domain.valueobject.VariantId;

import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public final class OrderItem {
    public static final int MAX_QUANTITY = 100_000;

    private final UUID id;
    private final ProductId productId;
    private final VariantId variantId;
    private final String productName;
    private final String sku;
    private final String thumbnail;
    private final Map<String, String> variantOptions;
    private final long unitPrice;
    private final int quantity;
    private final long subtotal;
    private final Instant createdAt;

    public OrderItem(
            UUID id,
            ProductId productId,
            VariantId variantId,
            String productName,
            String sku,
            String thumbnail,
            Map<String, String> variantOptions,
            long unitPrice,
            int quantity,
            Instant createdAt
    ) {
        if (quantity < 1 || quantity > MAX_QUANTITY) {
            throw new AppException(ErrorCode.INVALID_INPUT, "Invalid order item quantity");
        }
        if (unitPrice <= 0) {
            throw new AppException(ErrorCode.INVALID_INPUT, "Order item unit price must be positive");
        }
        this.id = Objects.requireNonNull(id, "OrderItem id cannot be null");
        this.productId = Objects.requireNonNull(productId, "ProductId cannot be null");
        this.variantId = Objects.requireNonNull(variantId, "VariantId cannot be null");
        if (productName == null || productName.isBlank()) {
            throw new AppException(ErrorCode.INVALID_INPUT, "Product name is required");
        }
        if (sku == null || sku.isBlank()) {
            throw new AppException(ErrorCode.INVALID_INPUT, "SKU is required");
        }
        this.productName = productName;
        this.sku = sku;
        this.thumbnail = thumbnail;
        this.variantOptions = variantOptions == null ? Map.of() : Map.copyOf(variantOptions);
        this.unitPrice = unitPrice;
        this.quantity = quantity;
        this.subtotal = Math.multiplyExact(unitPrice, (long) quantity);
        this.createdAt = createdAt == null ? Instant.now() : createdAt;
    }

    public static OrderItem create(
            ProductId productId,
            VariantId variantId,
            String productName,
            String sku,
            String thumbnail,
            Map<String, String> variantOptions,
            long unitPrice,
            int quantity,
            Instant now
    ) {
        return new OrderItem(
                UUID.randomUUID(),
                productId,
                variantId,
                productName,
                sku,
                thumbnail,
                variantOptions,
                unitPrice,
                quantity,
                now
        );
    }

    public UUID getId() { return id; }
    public ProductId getProductId() { return productId; }
    public VariantId getVariantId() { return variantId; }
    public String getProductName() { return productName; }
    public String getSku() { return sku; }
    public String getThumbnail() { return thumbnail; }
    public Map<String, String> getVariantOptions() { return variantOptions; }
    public long getUnitPrice() { return unitPrice; }
    public int getQuantity() { return quantity; }
    public long getSubtotal() { return subtotal; }
    public Instant getCreatedAt() { return createdAt; }
}
