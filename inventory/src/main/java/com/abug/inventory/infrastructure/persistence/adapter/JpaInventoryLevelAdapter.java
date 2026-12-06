package com.abug.inventory.infrastructure.persistence.adapter;

import com.abug.inventory.application.port.out.InventoryLevelRepository;
import com.abug.inventory.domain.model.InventoryLevel;
import com.abug.inventory.domain.valueobject.InventoryItemId;
import com.abug.inventory.domain.valueobject.InventoryLevelId;
import com.abug.inventory.domain.valueobject.StockLocationId;
import com.abug.inventory.infrastructure.persistence.entity.InventoryLevelEntity;
import com.abug.inventory.infrastructure.persistence.jpa.InventoryLevelJpaRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class JpaInventoryLevelAdapter implements InventoryLevelRepository {
    private final InventoryLevelJpaRepository jpaRepository;

    @Override
    public InventoryLevel save(InventoryLevel level) {
        InventoryLevelEntity entity = jpaRepository.findById(level.id().value())
                .map(existing -> {
                    existing.updateFrom(
                            level.stockedQuantity(),
                            level.reservedQuantity(),
                            level.incomingQuantity(),
                            level.lowStockThreshold(),
                            level.updatedAt()
                    );
                    return existing;
                })
                .orElseGet(() -> new InventoryLevelEntity(
                        level.id().value(),
                        level.inventoryItemId().value(),
                        level.locationId().value(),
                        level.stockedQuantity(),
                        level.reservedQuantity(),
                        level.incomingQuantity(),
                        level.lowStockThreshold(),
                        level.version(),
                        level.createdAt(),
                        level.updatedAt()
                ));
        return toDomain(jpaRepository.saveAndFlush(entity));
    }

    @Override
    public Optional<InventoryLevel> findById(InventoryLevelId id) {
        return jpaRepository.findById(id.value()).map(this::toDomain);
    }

    @Override
    public Optional<InventoryLevel> findByItemAndLocation(InventoryItemId itemId, StockLocationId locationId) {
        return jpaRepository.findByInventoryItemIdAndLocationId(itemId.value(), locationId.value())
                .map(this::toDomain);
    }

    @Override
    public List<InventoryLevel> findByItemId(InventoryItemId itemId) {
        return jpaRepository.findByInventoryItemId(itemId.value()).stream().map(this::toDomain).toList();
    }

    @Override
    public List<InventoryLevel> findByLocationId(StockLocationId locationId) {
        return jpaRepository.findByLocationId(locationId.value()).stream().map(this::toDomain).toList();
    }

    @Override
    public List<InventoryLevel> findAll() {
        return jpaRepository.findAll().stream().map(this::toDomain).toList();
    }

    @Override
    public boolean existsByLocationId(StockLocationId locationId) {
        return jpaRepository.existsByLocationId(locationId.value());
    }

    @Override
    public Optional<InventoryLevel> reserveAtomic(
            InventoryItemId itemId,
            StockLocationId locationId,
            int quantity,
            boolean allowBackorder,
            Instant now
    ) {
        int updated = jpaRepository.reserveAtomic(itemId.value(), locationId.value(), quantity, allowBackorder, now);
        if (updated == 0) {
            return Optional.empty();
        }
        return findByItemAndLocation(itemId, locationId);
    }

    @Override
    public Optional<InventoryLevel> releaseAtomic(
            InventoryItemId itemId,
            StockLocationId locationId,
            int quantity,
            Instant now
    ) {
        int updated = jpaRepository.releaseAtomic(itemId.value(), locationId.value(), quantity, now);
        if (updated == 0) {
            return Optional.empty();
        }
        return findByItemAndLocation(itemId, locationId);
    }

    @Override
    public Optional<InventoryLevel> fulfillAtomic(
            InventoryItemId itemId,
            StockLocationId locationId,
            int quantity,
            Instant now
    ) {
        int updated = jpaRepository.fulfillAtomic(itemId.value(), locationId.value(), quantity, now);
        if (updated == 0) {
            return Optional.empty();
        }
        return findByItemAndLocation(itemId, locationId);
    }

    @Override
    public Optional<InventoryLevel> restockAtomic(
            InventoryItemId itemId,
            StockLocationId locationId,
            int quantity,
            Instant now
    ) {
        int updated = jpaRepository.restockAtomic(itemId.value(), locationId.value(), quantity, now);
        if (updated == 0) {
            return Optional.empty();
        }
        return findByItemAndLocation(itemId, locationId);
    }

    @Override
    public Optional<InventoryLevel> adjustStockedAtomic(
            InventoryItemId itemId,
            StockLocationId locationId,
            int delta,
            Instant now
    ) {
        int updated = jpaRepository.adjustStockedAtomic(itemId.value(), locationId.value(), delta, now);
        if (updated == 0) {
            return Optional.empty();
        }
        return findByItemAndLocation(itemId, locationId);
    }

    private InventoryLevel toDomain(InventoryLevelEntity e) {
        return InventoryLevel.reconstitute(
                new InventoryLevelId(e.getId()),
                new InventoryItemId(e.getInventoryItemId()),
                new StockLocationId(e.getLocationId()),
                e.getStockedQuantity(),
                e.getReservedQuantity(),
                e.getIncomingQuantity(),
                e.getLowStockThreshold(),
                e.getVersion(),
                e.getCreatedAt(),
                e.getUpdatedAt()
        );
    }
}

