package com.abug.fulfillment.infrastructure.persistence.entity;

import com.abug.fulfillment.domain.model.FulfillmentOrderStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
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
@Table(
        name = "fulfillment_order",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_fulfillment_order_order_location", columnNames = {"order_id", "location_id"})
        },
        indexes = {
                @Index(name = "idx_fulfillment_order_order_id", columnList = "order_id"),
                @Index(name = "idx_fulfillment_order_status_location", columnList = "status, location_id")
        }
)
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class FulfillmentOrderEntity {

    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Column(name = "order_id", nullable = false, updatable = false)
    private UUID orderId;

    @Column(name = "order_number", length = 64)
    private String orderNumber;

    @Column(name = "buyer_id")
    private UUID buyerId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private FulfillmentOrderStatus status;

    @Column(name = "location_id", nullable = false, updatable = false)
    private UUID locationId;

    @Column(name = "location_code_snapshot", nullable = false, length = 64)
    private String locationCodeSnapshot;

    @Column(name = "location_name_snapshot", nullable = false, length = 150)
    private String locationNameSnapshot;

    @Column(name = "origin_address_snapshot_id", nullable = false)
    private UUID originAddressSnapshotId;

    @Column(name = "shipping_option_id")
    private UUID shippingOptionId;

    @Column(name = "shipping_option_code", length = 64)
    private String shippingOptionCode;

    @Column(name = "shipping_option_name", length = 150)
    private String shippingOptionName;

    @Column(name = "shipping_fee_allocated", nullable = false)
    private long shippingFeeAllocated;

    @Column(name = "currency_code", nullable = false, length = 3)
    private String currencyCode;

    @Column(name = "destination_address_id", nullable = false)
    private UUID destinationAddressId;

    @Column(name = "order_canceled", nullable = false)
    private boolean orderCanceled = false;

    @Column(name = "eligible_at", nullable = false)
    private Instant eligibleAt;

    @Column(name = "canceled_at")
    private Instant canceledAt;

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

    public static FulfillmentOrderEntity create(
            UUID orderId,
            String orderNumber,
            UUID buyerId,
            FulfillmentOrderStatus status,
            UUID locationId,
            String locationCodeSnapshot,
            String locationNameSnapshot,
            UUID originAddressSnapshotId,
            UUID shippingOptionId,
            String shippingOptionCode,
            String shippingOptionName,
            long shippingFeeAllocated,
            String currencyCode,
            UUID destinationAddressId,
            Instant eligibleAt,
            String metadata) {
        FulfillmentOrderEntity entity = new FulfillmentOrderEntity();
        entity.id = UUID.randomUUID();
        entity.orderId = orderId;
        entity.orderNumber = orderNumber;
        entity.buyerId = buyerId;
        entity.status = status;
        entity.locationId = locationId;
        entity.locationCodeSnapshot = locationCodeSnapshot;
        entity.locationNameSnapshot = locationNameSnapshot;
        entity.originAddressSnapshotId = originAddressSnapshotId;
        entity.shippingOptionId = shippingOptionId;
        entity.shippingOptionCode = shippingOptionCode;
        entity.shippingOptionName = shippingOptionName;
        entity.shippingFeeAllocated = shippingFeeAllocated;
        entity.currencyCode = currencyCode;
        entity.destinationAddressId = destinationAddressId;
        entity.eligibleAt = eligibleAt != null ? eligibleAt : Instant.now();
        entity.metadata = metadata;
        return entity;
    }
}

