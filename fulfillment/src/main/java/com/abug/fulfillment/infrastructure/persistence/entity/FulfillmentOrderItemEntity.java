package com.abug.fulfillment.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

@Entity
@Table(name = "fulfillment_order_item", indexes = {
        @Index(name = "idx_fo_item_fo_id", columnList = "fulfillment_order_id"),
        @Index(name = "idx_fo_item_order_item_id", columnList = "order_item_id")
})
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class FulfillmentOrderItemEntity {

    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Column(name = "fulfillment_order_id", nullable = false, updatable = false)
    private UUID fulfillmentOrderId;

    @Column(name = "order_item_id", nullable = false, updatable = false)
    private UUID orderItemId;

    @Column(name = "product_id", nullable = false)
    private UUID productId;

    @Column(name = "variant_id", nullable = false)
    private UUID variantId;

    @Column(nullable = false, length = 128)
    private String sku;

    @Column(name = "product_name", nullable = false, length = 255)
    private String productName;

    @Column(name = "quantity_allocated", nullable = false)
    private int quantityAllocated;

    @Column(name = "quantity_fulfilled", nullable = false)
    private int quantityFulfilled = 0;

    @Column(name = "requires_shipping", nullable = false)
    private boolean requiresShipping = true;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public int getQuantityRemaining() {
        return Math.max(0, quantityAllocated - quantityFulfilled);
    }

    public static FulfillmentOrderItemEntity create(
            UUID fulfillmentOrderId,
            UUID orderItemId,
            UUID productId,
            UUID variantId,
            String sku,
            String productName,
            int quantityAllocated,
            boolean requiresShipping) {
        FulfillmentOrderItemEntity entity = new FulfillmentOrderItemEntity();
        entity.id = UUID.randomUUID();
        entity.fulfillmentOrderId = fulfillmentOrderId;
        entity.orderItemId = orderItemId;
        entity.productId = productId;
        entity.variantId = variantId;
        entity.sku = sku;
        entity.productName = productName;
        entity.quantityAllocated = quantityAllocated;
        entity.quantityFulfilled = 0;
        entity.requiresShipping = requiresShipping;
        return entity;
    }
}

