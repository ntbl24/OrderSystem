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
@Table(name = "fulfillment_order_item_reservation", indexes = {
        @Index(name = "idx_fo_item_res_item_id", columnList = "fulfillment_order_item_id"),
        @Index(name = "idx_fo_item_res_reservation_id", columnList = "reservation_id")
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class FulfillmentOrderItemReservationEntity {

    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Column(name = "fulfillment_order_item_id", nullable = false, updatable = false)
    private UUID fulfillmentOrderItemId;

    @Column(name = "reservation_id", nullable = false, updatable = false)
    private UUID reservationId;

    @Column(name = "inventory_item_id")
    private UUID inventoryItemId;

    @Column(name = "location_id", nullable = false, updatable = false)
    private UUID locationId;

    @Column(nullable = false)
    private int quantity;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public static FulfillmentOrderItemReservationEntity create(
            UUID fulfillmentOrderItemId,
            UUID reservationId,
            UUID inventoryItemId,
            UUID locationId,
            int quantity) {
        FulfillmentOrderItemReservationEntity entity = new FulfillmentOrderItemReservationEntity();
        entity.id = UUID.randomUUID();
        entity.fulfillmentOrderItemId = fulfillmentOrderItemId;
        entity.reservationId = reservationId;
        entity.inventoryItemId = inventoryItemId;
        entity.locationId = locationId;
        entity.quantity = quantity;
        return entity;
    }
}

