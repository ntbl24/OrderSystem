package com.abug.inventory.application.port.in;

import com.abug.inventory.domain.model.InventoryAdjustment;
import com.abug.inventory.domain.model.InventoryLevel;
import com.abug.inventory.domain.valueobject.AdjustmentReason;
import com.abug.inventory.domain.valueobject.InventoryItemId;
import com.abug.inventory.domain.valueobject.StockLocationId;
import java.util.List;

public interface InventoryAdjustmentUseCase {
    InventoryLevel receiveStock(ReceiveStockCommand command);
    InventoryLevel recordStockCount(StockCountCommand command);
    InventoryLevel recordDamageOrLoss(DamageOrLossCommand command);
    InventoryLevel updateIncomingQuantity(UpdateIncomingCommand command);
    InventoryLevel updateLowStockThreshold(UpdateThresholdCommand command);
    List<InventoryAdjustment> listAdjustments(InventoryItemId itemId, StockLocationId locationId);

    record ReceiveStockCommand(
            InventoryItemId inventoryItemId,
            StockLocationId locationId,
            int quantity,
            String referenceId,
            String note
    ) {}

    record StockCountCommand(
            InventoryItemId inventoryItemId,
            StockLocationId locationId,
            int countedStockedQuantity,
            String referenceId,
            String note
    ) {}

    record DamageOrLossCommand(
            InventoryItemId inventoryItemId,
            StockLocationId locationId,
            int quantity,
            AdjustmentReason reason,
            String referenceId,
            String note
    ) {}

    record UpdateIncomingCommand(
            InventoryItemId inventoryItemId,
            StockLocationId locationId,
            int incomingQuantity,
            String referenceId,
            String note
    ) {}

    record UpdateThresholdCommand(
            InventoryItemId inventoryItemId,
            StockLocationId locationId,
            int lowStockThreshold
    ) {}
}

