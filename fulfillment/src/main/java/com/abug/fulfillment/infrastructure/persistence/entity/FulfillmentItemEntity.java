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
import org.hibernate.annotations.CreationTimestamp;

@Entity
@Table(name = "fulfillment_item", indexes = {
        @Index(name = "idx_fulfillment_item_fulfillment_id", columnList = "fulfillment_id"),
        @Index(name = "idx_fulfillment_item_fo_item_id", columnList = "fulfillment_order_item_id")
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class FulfillmentItemEntity {

    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Column(name = "fulfillment_id", nullable = false, updatable = false)
    private UUID fulfillmentId;

    @Column(name = "fulfillment_order_item_id", nullable = false, updatable = false)
    private UUID fulfillmentOrderItemId;

    @Column(name = "order_item_id", nullable = false, updatable = false)
    private UUID orderItemId;

    @Column(name = "variant_id", nullable = false)
    private UUID variantId;

    @Column(nullable = false, length = 128)
    private String sku;

    @Column(name = "product_name", nullable = false, length = 255)
    private String productName;

    @Column(nullable = false)
    private int quantity;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public static FulfillmentItemEntity create(
            UUID fulfillmentId,
            UUID fulfillmentOrderItemId,
            UUID orderItemId,
            UUID variantId,
            String sku,
            String productName,
            int quantity) {
        FulfillmentItemEntity entity = new FulfillmentItemEntity();
        entity.id = UUID.randomUUID();
        entity.fulfillmentId = fulfillmentId;
        entity.fulfillmentOrderItemId = fulfillmentOrderItemId;
        entity.orderItemId = orderItemId;
        entity.variantId = variantId;
        entity.sku = sku;
        entity.productName = productName;
        entity.quantity = quantity;
        return entity;
    }
}

