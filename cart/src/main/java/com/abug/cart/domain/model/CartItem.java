package com.abug.cart.domain.model;

import com.abug.cart.common.exception.AppException;
import com.abug.cart.common.exception.ErrorCode;
import com.abug.cart.domain.valueobject.CartItemId;
import com.abug.cart.domain.valueobject.ProductId;
import com.abug.cart.domain.valueobject.VariantId;

import java.util.Map;
import java.util.Objects;

public final class CartItem {
    public static final int MAX_QUANTITY = 100_000;

    private final CartItemId id;
    private final ProductId productId;
    private final VariantId variantId;
    private final String title;
    private final String sku;
    private final String thumbnail;
    private final Map<String, String> variantOptions;
    private final long unitPrice;
    private final int quantity;
    private final long subtotal;

    public CartItem(
            CartItemId id,
            ProductId productId,
            VariantId variantId,
            String title,
            String sku,
            String thumbnail,
            Map<String, String> variantOptions,
            long unitPrice,
            int quantity
    ) {
        validateQuantity(quantity);
        if (unitPrice <= 0) {
            throw new AppException(ErrorCode.INVALID_INPUT, "Unit price must be positive");
        }
        this.id = Objects.requireNonNull(id, "CartItemId cannot be null");
        this.productId = Objects.requireNonNull(productId, "ProductId cannot be null");
        this.variantId = Objects.requireNonNull(variantId, "VariantId cannot be null");
        if (title == null || title.isBlank()) {
            throw new AppException(ErrorCode.INVALID_INPUT, "Item title cannot be blank");
        }
        if (sku == null || sku.isBlank()) {
            throw new AppException(ErrorCode.INVALID_INPUT, "Item SKU cannot be blank");
        }
        this.title = title;
        this.sku = sku;
        this.thumbnail = thumbnail;
        this.variantOptions = variantOptions == null ? Map.of() : Map.copyOf(variantOptions);
        this.unitPrice = unitPrice;
        this.quantity = quantity;
        this.subtotal = Math.multiplyExact(unitPrice, (long) quantity);
    }

    public static CartItem create(
            ProductId productId,
            VariantId variantId,
            String title,
            String sku,
            String thumbnail,
            Map<String, String> variantOptions,
            long unitPrice,
            int quantity
    ) {
        return new CartItem(
                CartItemId.generate(),
                productId,
                variantId,
                title,
                sku,
                thumbnail,
                variantOptions,
                unitPrice,
                quantity
        );
    }

    public static void validateQuantity(int quantity) {
        if (quantity < 1 || quantity > MAX_QUANTITY) {
            throw new AppException(ErrorCode.INVALID_INPUT, "Invalid quantity");
        }
    }

    public CartItem withQuantity(int newQuantity) {
        return new CartItem(id, productId, variantId, title, sku, thumbnail, variantOptions, unitPrice, newQuantity);
    }

    public CartItem withCatalogSnapshot(
            ProductId newProductId,
            String newTitle,
            String newSku,
            String newThumbnail,
            Map<String, String> newOptions,
            long newUnitPrice
    ) {
        return new CartItem(id, newProductId, variantId, newTitle, newSku, newThumbnail, newOptions, newUnitPrice, quantity);
    }

    public CartItemId getId() { return id; }
    public ProductId getProductId() { return productId; }
    public VariantId getVariantId() { return variantId; }
    public String getTitle() { return title; }
    public String getSku() { return sku; }
    public String getThumbnail() { return thumbnail; }
    public Map<String, String> getVariantOptions() { return variantOptions; }
    public long getUnitPrice() { return unitPrice; }
    public int getQuantity() { return quantity; }
    public long getSubtotal() { return subtotal; }
}
