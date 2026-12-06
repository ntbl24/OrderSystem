package com.abug.inventory.application.usecase;

import com.abug.inventory.application.port.in.InventoryAdjustmentUseCase;
import com.abug.inventory.application.port.out.ClockPort;
import com.abug.inventory.application.port.out.CurrentUserPort;
import com.abug.inventory.application.port.out.IdempotencyPort;
import com.abug.inventory.application.port.out.InventoryAdjustmentRepository;
import com.abug.inventory.application.port.out.InventoryLevelRepository;
import com.abug.inventory.application.port.out.OutboxPort;
import com.abug.inventory.domain.exception.BusinessRuleViolationException;
import com.abug.inventory.domain.exception.ResourceNotFoundException;
import com.abug.inventory.domain.model.InventoryAdjustment;
import com.abug.inventory.domain.model.InventoryLevel;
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
public class InventoryAdjustmentService implements InventoryAdjustmentUseCase {
    private final InventoryLevelRepository levelRepository;
    private final InventoryAdjustmentRepository adjustmentRepository;
    private final IdempotencyPort idempotencyPort;
    private final OutboxPort outboxPort;
    private final CurrentUserPort currentUser;
    private final ClockPort clock;

    @Override
    @Transactional
    public InventoryLevel receiveStock(ReceiveStockCommand command) {
        if (command.quantity() <= 0) {
            throw new BusinessRuleViolationException("Received quantity must be positive");
        }
        if (isDuplicate("RECEIVE_STOCK", command.referenceId(),
                command.inventoryItemId() + ":" + command.locationId() + ":" + command.quantity())) {
            return getLevel(command.inventoryItemId(), command.locationId());
        }
        Instant now = clock.now();
        InventoryLevel updated = levelRepository.restockAtomic(
                command.inventoryItemId(), command.locationId(), command.quantity(), now)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Inventory level not found for item " + command.inventoryItemId() + " at location " + command.locationId()));

        recordAdjustment(updated, InventoryField.STOCKED, command.quantity(), updated.stockedQuantity(),
                AdjustmentReason.RESTOCK, "RECEIVE_STOCK", command.referenceId(), command.note(), now);
        return updated;
    }

    @Override
    @Transactional
    public InventoryLevel recordStockCount(StockCountCommand command) {
        if (command.countedStockedQuantity() < 0) {
            throw new BusinessRuleViolationException("Counted stocked quantity cannot be negative");
        }
        if (isDuplicate("STOCK_COUNT", command.referenceId(),
                command.inventoryItemId() + ":" + command.locationId() + ":" + command.countedStockedQuantity())) {
            return getLevel(command.inventoryItemId(), command.locationId());
        }
        InventoryLevel level = getLevel(command.inventoryItemId(), command.locationId());
        int delta = command.countedStockedQuantity() - level.stockedQuantity();
        if (delta == 0) {
            return level;
        }
        Instant now = clock.now();
        level.adjustStocked(delta, now);
        InventoryLevel updated = levelRepository.adjustStockedAtomic(
                command.inventoryItemId(), command.locationId(), delta, now)
                .orElseThrow(() -> new BusinessRuleViolationException(
                        "Cannot adjust stocked quantity below reserved quantity"));

        recordAdjustment(updated, InventoryField.STOCKED, delta, updated.stockedQuantity(),
                AdjustmentReason.STOCK_COUNT, "STOCK_COUNT", command.referenceId(), command.note(), now);
        publishLowStockAlertIfNeeded(updated);
        return updated;
    }

    @Override
    @Transactional
    public InventoryLevel recordDamageOrLoss(DamageOrLossCommand command) {
        if (command.quantity() <= 0) {
            throw new BusinessRuleViolationException("Damage or loss quantity must be positive");
        }
        if (command.reason() != AdjustmentReason.DAMAGED && command.reason() != AdjustmentReason.LOST) {
            throw new BusinessRuleViolationException("Reason must be DAMAGED or LOST");
        }
        if (isDuplicate("DAMAGE_OR_LOSS", command.referenceId(),
                command.inventoryItemId() + ":" + command.locationId() + ":" + command.quantity() + ":" + command.reason())) {
            return getLevel(command.inventoryItemId(), command.locationId());
        }
        InventoryLevel level = getLevel(command.inventoryItemId(), command.locationId());
        int delta = -command.quantity();
        Instant now = clock.now();
        level.adjustStocked(delta, now);
        InventoryLevel updated = levelRepository.adjustStockedAtomic(
                command.inventoryItemId(), command.locationId(), delta, now)
                .orElseThrow(() -> new BusinessRuleViolationException(
                        "Cannot reduce stocked quantity below reserved quantity"));

        recordAdjustment(updated, InventoryField.STOCKED, delta, updated.stockedQuantity(),
                command.reason(), "DAMAGE_OR_LOSS", command.referenceId(), command.note(), now);
        publishLowStockAlertIfNeeded(updated);
        return updated;
    }

    @Override
    @Transactional
    public InventoryLevel updateIncomingQuantity(UpdateIncomingCommand command) {
        if (command.incomingQuantity() < 0) {
            throw new BusinessRuleViolationException("Incoming quantity cannot be negative");
        }
        if (isDuplicate("UPDATE_INCOMING", command.referenceId(),
                command.inventoryItemId() + ":" + command.locationId() + ":" + command.incomingQuantity())) {
            return getLevel(command.inventoryItemId(), command.locationId());
        }
        InventoryLevel level = getLevel(command.inventoryItemId(), command.locationId());
        int delta = command.incomingQuantity() - level.incomingQuantity();
        Instant now = clock.now();
        level.setIncomingQuantity(command.incomingQuantity(), now);
        InventoryLevel saved = levelRepository.save(level);

        if (delta != 0) {
            recordAdjustment(saved, InventoryField.INCOMING, delta, saved.incomingQuantity(),
                    AdjustmentReason.INCOMING_UPDATED, "UPDATE_INCOMING", command.referenceId(), command.note(), now);
        }
        return saved;
    }

    @Override
    @Transactional
    public InventoryLevel updateLowStockThreshold(UpdateThresholdCommand command) {
        InventoryLevel level = getLevel(command.inventoryItemId(), command.locationId());
        level.setLowStockThreshold(command.lowStockThreshold(), clock.now());
        InventoryLevel saved = levelRepository.save(level);
        publishLowStockAlertIfNeeded(saved);
        return saved;
    }

    @Override
    public List<InventoryAdjustment> listAdjustments(InventoryItemId itemId, StockLocationId locationId) {
        if (locationId != null) {
            return adjustmentRepository.findByItemAndLocation(itemId, locationId);
        }
        return adjustmentRepository.findByItemId(itemId);
    }

    private InventoryLevel getLevel(InventoryItemId itemId, StockLocationId locationId) {
        return levelRepository.findByItemAndLocation(itemId, locationId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Inventory level not found for item " + itemId + " at location " + locationId));
    }

    private boolean isDuplicate(String operation, String referenceId, String canonicalPayload) {
        if (referenceId == null || referenceId.isBlank()) {
            return false;
        }
        return idempotencyPort.checkAndRecord(operation, referenceId, PayloadHasher.sha256(canonicalPayload));
    }

    private void recordAdjustment(
            InventoryLevel level,
            InventoryField field,
            int delta,
            int quantityAfter,
            AdjustmentReason reason,
            String referenceType,
            String referenceId,
            String note,
            Instant now
    ) {
        adjustmentRepository.save(InventoryAdjustment.record(
                level.inventoryItemId(),
                level.locationId(),
                field,
                delta,
                quantityAfter,
                reason,
                referenceType,
                referenceId,
                note,
                currentUser.currentActor(),
                now
        ));
        outboxPort.publish("InventoryAdjusted", level.id().value(), Map.of(
                "inventoryItemId", level.inventoryItemId().toString(),
                "locationId", level.locationId().toString(),
                "field", field.name(),
                "delta", delta,
                "quantityAfter", quantityAfter,
                "reason", reason.name()
        ));
    }

    private void publishLowStockAlertIfNeeded(InventoryLevel level) {
        if (level.isOutOfStock()) {
            outboxPort.publish("OutOfStockAlert", level.id().value(), Map.of(
                    "inventoryItemId", level.inventoryItemId().toString(),
                    "locationId", level.locationId().toString(),
                    "availableQuantity", level.availableQuantity()
            ));
        } else if (level.isLowStock()) {
            outboxPort.publish("LowStockAlert", level.id().value(), Map.of(
                    "inventoryItemId", level.inventoryItemId().toString(),
                    "locationId", level.locationId().toString(),
                    "availableQuantity", level.availableQuantity(),
                    "lowStockThreshold", level.lowStockThreshold()
            ));
        }
    }
}

