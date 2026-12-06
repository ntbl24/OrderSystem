package com.abug.inventory.application.port.out;

import com.abug.inventory.domain.model.InventoryLevel;
import com.abug.inventory.domain.valueobject.InventoryItemId;
import com.abug.inventory.domain.valueobject.InventoryLevelId;
import com.abug.inventory.domain.valueobject.StockLocationId;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface InventoryLevelRepository {
    InventoryLevel save(InventoryLevel level);
    Optional<InventoryLevel> findById(InventoryLevelId id);
    Optional<InventoryLevel> findByItemAndLocation(InventoryItemId itemId, StockLocationId locationId);
    List<InventoryLevel> findByItemId(InventoryItemId itemId);
    List<InventoryLevel> findByLocationId(StockLocationId locationId);
    List<InventoryLevel> findAll();
    boolean existsByLocationId(StockLocationId locationId);

    /**
     * Atomic conditional SQL update to prevent overselling under concurrent requests.
     * Returns updated level if succeeded, or empty if stock condition was not met.
     */
    Optional<InventoryLevel> reserveAtomic(
            InventoryItemId itemId,
            StockLocationId locationId,
            int quantity,
            boolean allowBackorder,
            Instant now
    );

    Optional<InventoryLevel> releaseAtomic(
            InventoryItemId itemId,
            StockLocationId locationId,
            int quantity,
            Instant now
    );

    Optional<InventoryLevel> fulfillAtomic(
            InventoryItemId itemId,
            StockLocationId locationId,
            int quantity,
            Instant now
    );

    Optional<InventoryLevel> restockAtomic(
            InventoryItemId itemId,
            StockLocationId locationId,
            int quantity,
            Instant now
    );

    Optional<InventoryLevel> adjustStockedAtomic(
            InventoryItemId itemId,
            StockLocationId locationId,
            int delta,
            Instant now
    );
}

