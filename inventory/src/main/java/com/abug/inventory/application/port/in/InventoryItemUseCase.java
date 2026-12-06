package com.abug.inventory.application.port.in;

import com.abug.inventory.domain.model.InventoryItem;
import com.abug.inventory.domain.model.VariantInventoryItem;
import com.abug.inventory.domain.valueobject.InventoryItemId;
import com.abug.inventory.domain.valueobject.UnitOfMeasure;
import com.abug.inventory.domain.valueobject.VariantId;
import java.util.List;

public interface InventoryItemUseCase {
    InventoryItem createItem(CreateItemCommand command);
    VariantInventoryItem linkVariant(LinkVariantCommand command);
    InventoryItem syncFromCatalog(SyncFromCatalogCommand command);
    InventoryItem getItem(InventoryItemId itemId);
    InventoryItem getItemBySku(String sku);
    List<InventoryItem> listItems();
    List<VariantInventoryItem> getLinksForVariant(VariantId variantId);

    record CreateItemCommand(
            String sku,
            String title,
            boolean requiresShipping,
            UnitOfMeasure unitOfMeasure,
            VariantId variantId,
            Integer requiredQuantity
    ) {}

    record LinkVariantCommand(VariantId variantId, InventoryItemId inventoryItemId, int requiredQuantity) {}

    record SyncFromCatalogCommand(InventoryItemId itemId, String sku, String title) {}
}

