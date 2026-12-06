package com.abug.inventory.application.usecase;

import com.abug.inventory.application.port.in.InventoryLevelUseCase;
import com.abug.inventory.application.port.out.ClockPort;
import com.abug.inventory.application.port.out.CurrentUserPort;
import com.abug.inventory.application.port.out.InventoryAdjustmentRepository;
import com.abug.inventory.application.port.out.InventoryItemRepository;
import com.abug.inventory.application.port.out.InventoryLevelRepository;
import com.abug.inventory.application.port.out.OutboxPort;
import com.abug.inventory.application.port.out.StockLocationRepository;
import com.abug.inventory.domain.exception.ConflictException;
import com.abug.inventory.domain.exception.ResourceNotFoundException;
import com.abug.inventory.domain.model.InventoryAdjustment;
import com.abug.inventory.domain.model.InventoryLevel;
import com.abug.inventory.domain.model.StockLocation;
import com.abug.inventory.domain.valueobject.AdjustmentReason;
import com.abug.inventory.domain.valueobject.InventoryField;
import com.abug.inventory.domain.valueobject.InventoryItemId;
import com.abug.inventory.domain.valueobject.StockLocationId;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class InventoryLevelService implements InventoryLevelUseCase {
    private final InventoryLevelRepository levelRepository;
    private final InventoryItemRepository itemRepository;
    private final StockLocationRepository locationRepository;
    private final InventoryAdjustmentRepository adjustmentRepository;
    private final OutboxPort outboxPort;
    private final CurrentUserPort currentUser;
    private final ClockPort clock;

    @Override
    @Transactional
    public InventoryLevel activateLevel(ActivateLevelCommand command) {
        if (itemRepository.findById(command.inventoryItemId()).isEmpty()) {
            throw new ResourceNotFoundException("Inventory item not found: " + command.inventoryItemId());
        }
        StockLocation location = locationRepository.findById(command.locationId())
                .orElseThrow(() -> new ResourceNotFoundException("Stock location not found: " + command.locationId()));
        location.ensureUsableForStockOperations();

        if (levelRepository.findByItemAndLocation(command.inventoryItemId(), command.locationId()).isPresent()) {
            throw new ConflictException("Inventory level already exists for item "
                    + command.inventoryItemId() + " at location " + command.locationId());
        }

        Instant now = clock.now();
        InventoryLevel level = InventoryLevel.create(
                command.inventoryItemId(),
                command.locationId(),
                command.initialStockedQuantity(),
                command.incomingQuantity(),
                command.lowStockThreshold(),
                now
        );
        InventoryLevel saved = levelRepository.save(level);
        String actor = currentUser.currentActor();

        if (command.initialStockedQuantity() > 0) {
            adjustmentRepository.save(InventoryAdjustment.record(
                    saved.inventoryItemId(),
                    saved.locationId(),
                    InventoryField.STOCKED,
                    command.initialStockedQuantity(),
                    saved.stockedQuantity(),
                    AdjustmentReason.INITIAL_STOCK,
                    "LEVEL_ACTIVATION",
                    saved.id().toString(),
                    command.note(),
                    actor,
                    now
            ));
        }
        if (command.incomingQuantity() > 0) {
            adjustmentRepository.save(InventoryAdjustment.record(
                    saved.inventoryItemId(),
                    saved.locationId(),
                    InventoryField.INCOMING,
                    command.incomingQuantity(),
                    saved.incomingQuantity(),
                    AdjustmentReason.INCOMING_UPDATED,
                    "LEVEL_ACTIVATION",
                    saved.id().toString(),
                    command.note(),
                    actor,
                    now
            ));
        }

        outboxPort.publish("InventoryLevelActivated", saved.id().value(), Map.of(
                "levelId", saved.id().toString(),
                "inventoryItemId", saved.inventoryItemId().toString(),
                "locationId", saved.locationId().toString(),
                "stockedQuantity", saved.stockedQuantity(),
                "availableQuantity", saved.availableQuantity()
        ));
        return saved;
    }

    @Override
    public InventoryLevel getLevel(InventoryItemId itemId, StockLocationId locationId) {
        return levelRepository.findByItemAndLocation(itemId, locationId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Inventory level not found for item " + itemId + " at location " + locationId));
    }

    @Override
    public List<InventoryLevel> listByItem(InventoryItemId itemId) {
        return levelRepository.findByItemId(itemId);
    }

    @Override
    public List<InventoryLevel> listByLocation(StockLocationId locationId) {
        return levelRepository.findByLocationId(locationId);
    }
}

