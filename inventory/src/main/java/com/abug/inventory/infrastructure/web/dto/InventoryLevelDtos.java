package com.abug.inventory.infrastructure.web.dto;

import com.abug.inventory.domain.model.InventoryAdjustment;
import com.abug.inventory.domain.model.InventoryLevel;
import com.abug.inventory.domain.valueobject.AdjustmentReason;
import com.abug.inventory.domain.valueobject.InventoryField;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.UUID;

public final class InventoryLevelDtos {
    private InventoryLevelDtos() {}

    public record ActivateLevelRequest(
            @NotNull(message = "inventoryItemId is required") UUID inventoryItemId,
            @NotNull(message = "locationId is required") UUID locationId,
            @Min(value = 0, message = "initialStockedQuantity must not be negative") int initialStockedQuantity,
            @Min(value = 0, message = "incomingQuantity must not be negative") int incomingQuantity,
            @Min(value = 0, message = "lowStockThreshold must not be negative") int lowStockThreshold,
            String note
    ) {}

    public record ReceiveStockRequest(
            @NotNull(message = "locationId is required") UUID locationId,
            @Min(value = 1, message = "quantity must be positive") int quantity,
            String referenceId,
            String note
    ) {}

    public record StockCountRequest(
            @NotNull(message = "locationId is required") UUID locationId,
            @Min(value = 0, message = "countedStockedQuantity must not be negative") int countedStockedQuantity,
            String referenceId,
            String note
    ) {}

    public record DamageOrLossRequest(
            @NotNull(message = "locationId is required") UUID locationId,
            @Min(value = 1, message = "quantity must be positive") int quantity,
            @NotNull(message = "reason is required") AdjustmentReason reason,
            String referenceId,
            String note
    ) {}

    public record UpdateIncomingRequest(
            @NotNull(message = "locationId is required") UUID locationId,
            @Min(value = 0, message = "incomingQuantity must not be negative") int incomingQuantity,
            String referenceId,
            String note
    ) {}

    public record UpdateThresholdRequest(
            @NotNull(message = "locationId is required") UUID locationId,
            @Min(value = 0, message = "lowStockThreshold must not be negative") int lowStockThreshold
    ) {}

    public record InventoryLevelResponse(
            UUID id,
            UUID inventoryItemId,
            UUID locationId,
            int stockedQuantity,
            int reservedQuantity,
            int availableQuantity,
            int incomingQuantity,
            int lowStockThreshold,
            boolean lowStock,
            boolean outOfStock,
            Instant updatedAt
    ) {
        public static InventoryLevelResponse from(InventoryLevel level) {
            return new InventoryLevelResponse(
                    level.id().value(),
                    level.inventoryItemId().value(),
                    level.locationId().value(),
                    level.stockedQuantity(),
                    level.reservedQuantity(),
                    level.availableQuantity(),
                    level.incomingQuantity(),
                    level.lowStockThreshold(),
                    level.isLowStock(),
                    level.isOutOfStock(),
                    level.updatedAt()
            );
        }
    }

    public record InventoryAdjustmentResponse(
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
        public static InventoryAdjustmentResponse from(InventoryAdjustment adj) {
            return new InventoryAdjustmentResponse(
                    adj.id().value(),
                    adj.inventoryItemId().value(),
                    adj.locationId().value(),
                    adj.field(),
                    adj.delta(),
                    adj.quantityAfter(),
                    adj.reason(),
                    adj.referenceType(),
                    adj.referenceId(),
                    adj.note(),
                    adj.createdBy(),
                    adj.createdAt()
            );
        }
    }
}

