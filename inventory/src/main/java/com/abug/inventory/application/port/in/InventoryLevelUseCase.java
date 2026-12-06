package com.abug.inventory.application.port.in;

import com.abug.inventory.domain.model.InventoryLevel;
import com.abug.inventory.domain.valueobject.InventoryItemId;
import com.abug.inventory.domain.valueobject.StockLocationId;
import java.util.List;

public interface InventoryLevelUseCase {
    InventoryLevel activateLevel(ActivateLevelCommand command);
    InventoryLevel getLevel(InventoryItemId itemId, StockLocationId locationId);
    List<InventoryLevel> listByItem(InventoryItemId itemId);
    List<InventoryLevel> listByLocation(StockLocationId locationId);

    record ActivateLevelCommand(
            InventoryItemId inventoryItemId,
            StockLocationId locationId,
            int initialStockedQuantity,
            int incomingQuantity,
            int lowStockThreshold,
            String note
    ) {}
}

