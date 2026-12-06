package com.abug.inventory.infrastructure.persistence.jpa;

import com.abug.inventory.infrastructure.persistence.entity.InventoryLevelEntity;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface InventoryLevelJpaRepository extends JpaRepository<InventoryLevelEntity, UUID> {
    Optional<InventoryLevelEntity> findByInventoryItemIdAndLocationId(UUID inventoryItemId, UUID locationId);
    List<InventoryLevelEntity> findByInventoryItemId(UUID inventoryItemId);
    List<InventoryLevelEntity> findByLocationId(UUID locationId);
    boolean existsByLocationId(UUID locationId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE InventoryLevelEntity l
            SET l.reservedQuantity = l.reservedQuantity + :qty,
                l.version = l.version + 1,
                l.updatedAt = :now
            WHERE l.inventoryItemId = :itemId
              AND l.locationId = :locationId
              AND (:allowBackorder = true OR (l.stockedQuantity - l.reservedQuantity) >= :qty)
            """)
    int reserveAtomic(
            @Param("itemId") UUID itemId,
            @Param("locationId") UUID locationId,
            @Param("qty") int qty,
            @Param("allowBackorder") boolean allowBackorder,
            @Param("now") Instant now
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE InventoryLevelEntity l
            SET l.reservedQuantity = l.reservedQuantity - :qty,
                l.version = l.version + 1,
                l.updatedAt = :now
            WHERE l.inventoryItemId = :itemId
              AND l.locationId = :locationId
              AND l.reservedQuantity >= :qty
            """)
    int releaseAtomic(
            @Param("itemId") UUID itemId,
            @Param("locationId") UUID locationId,
            @Param("qty") int qty,
            @Param("now") Instant now
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE InventoryLevelEntity l
            SET l.stockedQuantity = l.stockedQuantity - :qty,
                l.reservedQuantity = l.reservedQuantity - :qty,
                l.version = l.version + 1,
                l.updatedAt = :now
            WHERE l.inventoryItemId = :itemId
              AND l.locationId = :locationId
              AND l.reservedQuantity >= :qty
              AND l.stockedQuantity >= :qty
            """)
    int fulfillAtomic(
            @Param("itemId") UUID itemId,
            @Param("locationId") UUID locationId,
            @Param("qty") int qty,
            @Param("now") Instant now
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE InventoryLevelEntity l
            SET l.stockedQuantity = l.stockedQuantity + :qty,
                l.version = l.version + 1,
                l.updatedAt = :now
            WHERE l.inventoryItemId = :itemId
              AND l.locationId = :locationId
            """)
    int restockAtomic(
            @Param("itemId") UUID itemId,
            @Param("locationId") UUID locationId,
            @Param("qty") int qty,
            @Param("now") Instant now
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE InventoryLevelEntity l
            SET l.stockedQuantity = l.stockedQuantity + :delta,
                l.version = l.version + 1,
                l.updatedAt = :now
            WHERE l.inventoryItemId = :itemId
              AND l.locationId = :locationId
              AND (l.stockedQuantity + :delta) >= 0
              AND (l.stockedQuantity + :delta) >= l.reservedQuantity
            """)
    int adjustStockedAtomic(
            @Param("itemId") UUID itemId,
            @Param("locationId") UUID locationId,
            @Param("delta") int delta,
            @Param("now") Instant now
    );
}

