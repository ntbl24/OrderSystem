package com.abug.inventory.application.port.in;

import com.abug.inventory.domain.valueobject.InventoryItemId;
import com.abug.inventory.domain.valueobject.StockLocationId;
import com.abug.inventory.domain.valueobject.VariantId;
import java.util.List;

public interface AvailabilityQueryUseCase {
    AvailabilitySummary checkVariantAvailability(VariantId variantId, StockLocationId locationId);
    List<AvailabilitySummary> checkVariantsAvailability(List<VariantId> variantIds, StockLocationId locationId);
    ItemStockView getItemStock(InventoryItemId itemId);
    ItemStockView getItemStockBySku(String sku);

    record AvailabilitySummary(
            VariantId variantId,
            boolean available,
            int maxSellableQuantity,
            List<ComponentAvailability> components
    ) {}

    record ComponentAvailability(
            InventoryItemId inventoryItemId,
            String sku,
            StockLocationId locationId,
            int stockedQuantity,
            int reservedQuantity,
            int availableQuantity,
            int requiredQuantity
    ) {}

    record ItemStockView(
            InventoryItemId inventoryItemId,
            String sku,
            String title,
            int totalStocked,
            int totalReserved,
            int totalAvailable,
            int totalIncoming,
            List<LocationStockView> locations
    ) {}

    record LocationStockView(
            StockLocationId locationId,
            String locationName,
            int stockedQuantity,
            int reservedQuantity,
            int availableQuantity,
            int incomingQuantity,
            int lowStockThreshold,
            boolean lowStock,
            boolean outOfStock
    ) {}
}

