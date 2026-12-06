package com.abug.inventory.application.port.out;

import com.abug.inventory.domain.model.InventoryItem;
import com.abug.inventory.domain.valueobject.InventoryItemId;
import java.util.List;
import java.util.Optional;

public interface InventoryItemRepository {
    InventoryItem save(InventoryItem item);
    Optional<InventoryItem> findById(InventoryItemId id);
    Optional<InventoryItem> findBySku(String sku);
    List<InventoryItem> findAll();
    boolean existsBySku(String sku);
}

