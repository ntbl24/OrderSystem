package com.abug.inventory.application.port.out;

import com.abug.inventory.domain.model.InventoryAdjustment;
import com.abug.inventory.domain.valueobject.InventoryItemId;
import com.abug.inventory.domain.valueobject.StockLocationId;
import java.util.List;

public interface InventoryAdjustmentRepository {
    InventoryAdjustment save(InventoryAdjustment adjustment);
    List<InventoryAdjustment> findByItemId(InventoryItemId itemId);
    List<InventoryAdjustment> findByItemAndLocation(InventoryItemId itemId, StockLocationId locationId);
    List<InventoryAdjustment> findByReferenceId(String referenceId);
}

