package com.abug.inventory.domain.model;

import com.abug.inventory.domain.valueobject.AdjustmentReason;
import com.abug.inventory.domain.valueobject.InventoryAdjustmentId;
import com.abug.inventory.domain.valueobject.InventoryField;
import com.abug.inventory.domain.valueobject.InventoryItemId;
import com.abug.inventory.domain.valueobject.StockLocationId;
import java.time.Instant;
import java.util.Objects;

/**
 * Append-only immutable ledger entry for every inventory quantity mutation (BR-I10).
 */
public final class InventoryAdjustment {
    private final InventoryAdjustmentId id;
    private final InventoryItemId inventoryItemId;
    private final StockLocationId locationId;
    private final InventoryField field;
    private final int delta;
    private final int quantityAfter;
    private final AdjustmentReason reason;
    private final String referenceType;
    private final String referenceId;
    private final String note;
    private final String createdBy;
    private final Instant createdAt;

    private InventoryAdjustment(
            InventoryAdjustmentId id,
            InventoryItemId inventoryItemId,
            StockLocationId locationId,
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
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.inventoryItemId = Objects.requireNonNull(inventoryItemId, "inventoryItemId must not be null");
        this.locationId = Objects.requireNonNull(locationId, "locationId must not be null");
        this.field = Objects.requireNonNull(field, "field must not be null");
        this.delta = delta;
        this.quantityAfter = quantityAfter;
        this.reason = Objects.requireNonNull(reason, "reason must not be null");
        this.referenceType = referenceType;
        this.referenceId = referenceId;
        this.note = note;
        this.createdBy = createdBy;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
    }

    public static InventoryAdjustment record(
            InventoryItemId inventoryItemId,
            StockLocationId locationId,
            InventoryField field,
            int delta,
            int quantityAfter,
            AdjustmentReason reason,
            String referenceType,
            String referenceId,
            String note,
            String createdBy,
            Instant now
    ) {
        return new InventoryAdjustment(
                InventoryAdjustmentId.generate(),
                inventoryItemId,
                locationId,
                field,
                delta,
                quantityAfter,
                reason,
                referenceType,
                referenceId,
                note,
                createdBy,
                now
        );
    }

    public static InventoryAdjustment reconstitute(
            InventoryAdjustmentId id,
            InventoryItemId inventoryItemId,
            StockLocationId locationId,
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
        return new InventoryAdjustment(
                id,
                inventoryItemId,
                locationId,
                field,
                delta,
                quantityAfter,
                reason,
                referenceType,
                referenceId,
                note,
                createdBy,
                createdAt
        );
    }

    public InventoryAdjustmentId id() { return id; }
    public InventoryItemId inventoryItemId() { return inventoryItemId; }
    public StockLocationId locationId() { return locationId; }
    public InventoryField field() { return field; }
    public int delta() { return delta; }
    public int quantityAfter() { return quantityAfter; }
    public AdjustmentReason reason() { return reason; }
    public String referenceType() { return referenceType; }
    public String referenceId() { return referenceId; }
    public String note() { return note; }
    public String createdBy() { return createdBy; }
    public Instant createdAt() { return createdAt; }
}

