package com.abug.inventory.infrastructure.persistence.entity;

import com.abug.inventory.domain.valueobject.AdjustmentReason;
import com.abug.inventory.domain.valueobject.InventoryField;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(
        name = "inventory_adjustments",
        indexes = {
                @Index(name = "idx_adjustment_item_loc_created", columnList = "inventory_item_id, location_id, created_at"),
                @Index(name = "idx_adjustment_reference_id", columnList = "reference_id")
        }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class InventoryAdjustmentEntity {
    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Column(name = "inventory_item_id", nullable = false, updatable = false)
    private UUID inventoryItemId;

    @Column(name = "location_id", nullable = false, updatable = false)
    private UUID locationId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 32)
    private InventoryField field;

    @Column(nullable = false, updatable = false)
    private int delta;

    @Column(name = "quantity_after", nullable = false, updatable = false)
    private int quantityAfter;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 32)
    private AdjustmentReason reason;

    @Column(name = "reference_type", updatable = false, length = 64)
    private String referenceType;

    @Column(name = "reference_id", updatable = false, length = 128)
    private String referenceId;

    @Column(updatable = false, length = 500)
    private String note;

    @Column(name = "created_by", updatable = false, length = 128)
    private String createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public InventoryAdjustmentEntity(
            UUID id,
            UUID inventoryItemId,
            UUID locationId,
            InventoryField field,
            int delta,
            int quantityAfter,
            AdjustmentReason reason,
            String referenceType,
            String referenceId,
            String note,
            String createdBy,
            Instant createdAt
    ) {
        this.id = id;
        this.inventoryItemId = inventoryItemId;
        this.locationId = locationId;
        this.field = field;
        this.delta = delta;
        this.quantityAfter = quantityAfter;
        this.reason = reason;
        this.referenceType = referenceType;
        this.referenceId = referenceId;
        this.note = note;
        this.createdBy = createdBy;
        this.createdAt = createdAt;
    }
}

