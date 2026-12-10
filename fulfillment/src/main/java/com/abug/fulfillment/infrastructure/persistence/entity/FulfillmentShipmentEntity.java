package com.abug.fulfillment.infrastructure.persistence.entity;

import com.abug.fulfillment.domain.model.FulfillmentStatus;
import com.abug.fulfillment.domain.model.InventorySyncStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

@Entity
@Table(name = "fulfillment_shipment", indexes = {
        @Index(name = "idx_fulfillment_fo_id", columnList = "fulfillment_order_id"),
        @Index(name = "idx_fulfillment_order_id", columnList = "order_id"),
        @Index(name = "idx_fulfillment_status_sync", columnList = "status, inventory_sync_status"),
        @Index(name = "idx_fulfillment_tracking", columnList = "tracking_number")
})
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class FulfillmentShipmentEntity {

    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Column(name = "fulfillment_order_id", nullable = false, updatable = false)
    private UUID fulfillmentOrderId;

    @Column(name = "order_id", nullable = false, updatable = false)
    private UUID orderId;

    @Column(name = "location_id", nullable = false, updatable = false)
    private UUID locationId;

    @Column(name = "origin_address_snapshot_id", nullable = false)
    private UUID originAddressSnapshotId;

    @Column(name = "provider_id", nullable = false, length = 64)
    private String providerId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private FulfillmentStatus status;

    @Column(name = "tracking_number", length = 128)
    private String trackingNumber;

    @Column(name = "tracking_url", length = 500)
    private String trackingUrl;

    @Column(name = "provider_reference", nullable = false, unique = true, length = 128)
    private String providerReference;

    @Column(name = "provider_data", columnDefinition = "TEXT")
    private String providerData;

    @Column(name = "packed_at")
    private Instant packedAt;

    @Column(name = "shipped_at")
    private Instant shippedAt;

    @Column(name = "delivered_at")
    private Instant deliveredAt;

    @Column(name = "canceled_at")
    private Instant canceledAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "inventory_sync_status", nullable = false, length = 32)
    private InventorySyncStatus inventorySyncStatus = InventorySyncStatus.NOT_REQUIRED;

    @Column(name = "inventory_consumed_at")
    private Instant inventoryConsumedAt;

    @Column(name = "cancel_reason", length = 255)
    private String cancelReason;

    @Version
    @Column(name = "row_version")
    private Long rowVersion;

    @Column(columnDefinition = "TEXT")
    private String metadata;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public static FulfillmentShipmentEntity createCreating(
            UUID id,
            UUID fulfillmentOrderId,
            UUID orderId,
            UUID locationId,
            UUID originAddressSnapshotId,
            String providerId,
            String providerReference,
            String metadata) {
        FulfillmentShipmentEntity entity = new FulfillmentShipmentEntity();
        entity.id = id != null ? id : UUID.randomUUID();
        entity.fulfillmentOrderId = fulfillmentOrderId;
        entity.orderId = orderId;
        entity.locationId = locationId;
        entity.originAddressSnapshotId = originAddressSnapshotId;
        entity.providerId = providerId;
        entity.status = FulfillmentStatus.CREATING;
        entity.providerReference = providerReference;
        entity.inventorySyncStatus = InventorySyncStatus.NOT_REQUIRED;
        entity.metadata = metadata;
        return entity;
    }
}

