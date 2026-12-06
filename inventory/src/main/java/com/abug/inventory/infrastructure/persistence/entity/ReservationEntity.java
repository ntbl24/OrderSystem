package com.abug.inventory.infrastructure.persistence.entity;

import com.abug.inventory.domain.valueobject.ReservationStatus;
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

@Entity
@Table(
        name = "inventory_reservations",
        indexes = {
                @Index(name = "idx_reservation_reference_id", columnList = "reference_id"),
                @Index(name = "idx_reservation_item_loc", columnList = "inventory_item_id, location_id"),
                @Index(name = "idx_reservation_status_expires", columnList = "status, expires_at")
        }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ReservationEntity {
    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Column(name = "inventory_item_id", nullable = false, updatable = false)
    private UUID inventoryItemId;

    @Column(name = "location_id", nullable = false, updatable = false)
    private UUID locationId;

    @Column(nullable = false)
    private int quantity;

    @Column(name = "fulfilled_quantity", nullable = false)
    private int fulfilledQuantity;

    @Column(name = "line_item_id", length = 128)
    private String lineItemId;

    @Column(name = "reference_id", length = 128)
    private String referenceId;

    @Column(length = 500)
    private String description;

    @Column(name = "allow_backorder", nullable = false)
    private boolean allowBackorder;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private ReservationStatus status;

    @Column(name = "created_by", length = 128)
    private String createdBy;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Version
    private Long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public ReservationEntity(
            UUID id,
            UUID inventoryItemId,
            UUID locationId,
            int quantity,
            int fulfilledQuantity,
            String lineItemId,
            String referenceId,
            String description,
            boolean allowBackorder,
            ReservationStatus status,
            String createdBy,
            Instant expiresAt,
            Long version,
            Instant createdAt,
            Instant updatedAt
    ) {
        this.id = id;
        this.inventoryItemId = inventoryItemId;
        this.locationId = locationId;
        this.quantity = quantity;
        this.fulfilledQuantity = fulfilledQuantity;
        this.lineItemId = lineItemId;
        this.referenceId = referenceId;
        this.description = description;
        this.allowBackorder = allowBackorder;
        this.status = status;
        this.createdBy = createdBy;
        this.expiresAt = expiresAt;
        this.version = version;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public void updateFrom(int quantity, int fulfilledQuantity, String description, ReservationStatus status, Instant updatedAt) {
        this.quantity = quantity;
        this.fulfilledQuantity = fulfilledQuantity;
        this.description = description;
        this.status = status;
        this.updatedAt = updatedAt;
    }
}

