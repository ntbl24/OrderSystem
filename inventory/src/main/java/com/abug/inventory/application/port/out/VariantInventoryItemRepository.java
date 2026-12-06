package com.abug.inventory.application.port.out;

import com.abug.inventory.domain.model.VariantInventoryItem;
import com.abug.inventory.domain.valueobject.InventoryItemId;
import com.abug.inventory.domain.valueobject.VariantId;
import java.util.List;

public interface VariantInventoryItemRepository {
    VariantInventoryItem save(VariantInventoryItem link);
    List<VariantInventoryItem> findByVariantId(VariantId variantId);
    List<VariantInventoryItem> findByInventoryItemId(InventoryItemId inventoryItemId);
    boolean existsByVariantIdAndInventoryItemId(VariantId variantId, InventoryItemId inventoryItemId);
}

