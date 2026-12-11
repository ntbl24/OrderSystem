package com.abug.order.infrastructure.persistence.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(
        name = "order_item",
        indexes = {
                @Index(name = "idx_order_item_order_id", columnList = "order_id")
        }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class OrderItemEntity {
    @Id
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private OrderEntity order;

    @Column(name = "product_id", nullable = false)
    private UUID productId;

    @Column(name = "variant_id", nullable = false)
    private UUID variantId;

    @Column(name = "product_name", nullable = false)
    private String productName;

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

    @Column(name = "created_at", updatable = false, nullable = false)
    private Instant createdAt;

    public OrderItemEntity(
            UUID id,
            UUID productId,
            UUID variantId,
            String productName,
            String sku,
            String thumbnail,
            Map<String, String> variantOptions,
            long unitPrice,
            int quantity,
            long subtotal,
            Instant createdAt
    ) {
        this.id = id;
        this.productId = productId;
        this.variantId = variantId;
        this.productName = productName;
        this.sku = sku;
        this.thumbnail = thumbnail;
        this.variantOptions = variantOptions == null ? new HashMap<>() : new HashMap<>(variantOptions);
        this.unitPrice = unitPrice;
        this.quantity = quantity;
        this.subtotal = subtotal;
        this.createdAt = createdAt;
    }

    void attachTo(OrderEntity order) {
        this.order = order;
    }
}

