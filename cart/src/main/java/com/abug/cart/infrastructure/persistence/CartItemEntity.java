package com.abug.cart.infrastructure.persistence;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(
        name = "cart_item",
        indexes = {
                @Index(name = "idx_cart_item_cart_id", columnList = "cart_id")
        },
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_cart_item_cart_variant", columnNames = {"cart_id", "variant_id"})
        }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CartItemEntity {
    @Id
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cart_id", nullable = false)
    private CartEntity cart;

    @Column(name = "product_id", nullable = false)
    private UUID productId;

    @Column(name = "variant_id", nullable = false)
    private UUID variantId;

    @Column(name = "title", nullable = false)
    private String title;

    @Column(name = "sku", nullable = false)
    private String sku;

    @Column(name = "thumbnail")
    private String thumbnail;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "variant_options")
    private Map<String, String> variantOptions = new HashMap<>();

    @Column(name = "unit_price", nullable = false)
    private long unitPrice;

    @Column(name = "quantity", nullable = false)
    private int quantity;

    @Column(name = "subtotal", nullable = false)
    private long subtotal;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false, nullable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    CartItemEntity(
            UUID id,
            UUID productId,
            UUID variantId,
            String title,
            String sku,
            String thumbnail,
            Map<String, String> variantOptions,
            long unitPrice,
            int quantity,
            long subtotal
    ) {
        this.id = id;
        this.productId = productId;
        this.variantId = variantId;
        this.title = title;
        this.sku = sku;
        this.thumbnail = thumbnail;
        this.variantOptions = variantOptions == null ? new HashMap<>() : new HashMap<>(variantOptions);
        this.unitPrice = unitPrice;
        this.quantity = quantity;
        this.subtotal = subtotal;
    }

    void attachTo(CartEntity cart) {
        this.cart = cart;
    }
}
