package com.abug.inventory.application.usecase;

import com.abug.inventory.application.port.in.ReservationUseCase;
import com.abug.inventory.application.port.out.ClockPort;
import com.abug.inventory.application.port.out.CurrentUserPort;
import com.abug.inventory.application.port.out.IdempotencyPort;
import com.abug.inventory.application.port.out.InventoryAdjustmentRepository;
import com.abug.inventory.application.port.out.InventoryItemRepository;
import com.abug.inventory.application.port.out.InventoryLevelRepository;
import com.abug.inventory.application.port.out.OutboxPort;
import com.abug.inventory.application.port.out.ReservationRepository;
import com.abug.inventory.application.port.out.StockLocationRepository;
import com.abug.inventory.application.port.out.VariantInventoryItemRepository;
import com.abug.inventory.domain.exception.BusinessRuleViolationException;
import com.abug.inventory.domain.exception.InsufficientStockException;
import com.abug.inventory.domain.exception.ResourceNotFoundException;
import com.abug.inventory.domain.model.InventoryAdjustment;
import com.abug.inventory.domain.model.InventoryLevel;
import com.abug.inventory.domain.model.Reservation;
import com.abug.inventory.domain.model.StockLocation;
import com.abug.inventory.domain.model.VariantInventoryItem;
import com.abug.inventory.domain.valueobject.AdjustmentReason;
import com.abug.inventory.domain.valueobject.InventoryField;
import com.abug.inventory.domain.valueobject.InventoryItemId;
import com.abug.inventory.domain.valueobject.ReservationId;
import com.abug.inventory.domain.valueobject.StockLocationId;
import com.abug.inventory.domain.valueobject.VariantId;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReservationService implements ReservationUseCase {
    private final ReservationRepository reservationRepository;
    private final InventoryLevelRepository levelRepository;
    private final InventoryItemRepository itemRepository;
    private final VariantInventoryItemRepository variantLinkRepository;
    private final StockLocationRepository locationRepository;
    private final InventoryAdjustmentRepository adjustmentRepository;
    private final IdempotencyPort idempotencyPort;
    private final OutboxPort outboxPort;
    private final CurrentUserPort currentUser;
    private final ClockPort clock;

    @Override
    @Transactional
    public List<Reservation> reserve(ReserveStockCommand command) {
        if (command.lines() == null || command.lines().isEmpty()) {
            throw new BusinessRuleViolationException("Reservation lines must not be empty");
        }
        StockLocation location = resolveActiveLocation(command.locationId());
        if (isDuplicate("RESERVE", command.referenceId(), canonicalReservePayload(location.id(), command))) {
            return reservationRepository.findByReferenceId(command.referenceId());
        }

        Instant now = clock.now();
        String actor = currentUser.currentActor();
        Map<InventoryItemId, Integer> aggregated = new LinkedHashMap<>();
        Map<InventoryItemId, String> lineItemRefs = new LinkedHashMap<>();

        for (ReserveLine line : command.lines()) {
            if (line.quantity() <= 0) {
                throw new BusinessRuleViolationException("Reserve quantity must be positive");
            }
            for (ResolvedTarget target : resolveTargets(line.targetId(), line.quantity())) {
                aggregated.merge(target.itemId(), target.quantity(), Math::addExact);
                if (line.lineItemId() != null) {
                    lineItemRefs.putIfAbsent(target.itemId(), line.lineItemId());
                }
            }
        }

        List<InventoryItemId> sortedItems = aggregated.keySet().stream()
                .sorted(Comparator.comparing(id -> id.value().toString()))
                .toList();

        List<Reservation> created = new ArrayList<>(sortedItems.size());
        for (InventoryItemId itemId : sortedItems) {
            int qty = aggregated.get(itemId);
            InventoryLevel updated = levelRepository.reserveAtomic(
                    itemId, location.id(), qty, command.allowBackorder(), now)
                    .orElseThrow(() -> failReserve(itemId, location.id()));

            Reservation reservation = Reservation.create(
                    itemId,
                    location.id(),
                    qty,
                    lineItemRefs.get(itemId),
                    command.referenceId(),
                    command.description(),
                    command.allowBackorder(),
                    actor,
                    command.expiresAt(),
                    now
            );
            Reservation saved = reservationRepository.save(reservation);
            created.add(saved);

            adjustmentRepository.save(InventoryAdjustment.record(
                    itemId,
                    location.id(),
                    InventoryField.RESERVED,
                    qty,
                    updated.reservedQuantity(),
                    AdjustmentReason.RESERVED,
                    "RESERVATION",
                    command.referenceId() != null ? command.referenceId() : saved.id().toString(),
                    command.description(),
                    actor,
                    now
            ));
            outboxPort.publish("InventoryReserved", saved.id().value(), Map.of(
                    "reservationId", saved.id().toString(),
                    "inventoryItemId", itemId.toString(),
                    "locationId", location.id().toString(),
                    "quantity", qty,
                    "referenceId", command.referenceId() != null ? command.referenceId() : ""
            ));
            publishStockAlertsIfNeeded(updated);
        }
        return created;
    }

    @Override
    @Transactional
    public void releaseByReference(ReleaseByReferenceCommand command) {
        if (command.referenceId() == null || command.referenceId().isBlank()) {
            throw new BusinessRuleViolationException("referenceId must not be blank");
        }
        if (isDuplicate("RELEASE_BY_REFERENCE", command.referenceId(), command.referenceId())) {
            return;
        }
        Instant now = clock.now();
        String actor = currentUser.currentActor();
        List<Reservation> openReservations = reservationRepository.findOpenByReferenceId(command.referenceId());
        for (Reservation reservation : openReservations) {
            int released = reservation.release(now);
            reservationRepository.save(reservation);
            if (released > 0) {
                InventoryLevel updated = levelRepository.releaseAtomic(
                        reservation.inventoryItemId(), reservation.locationId(), released, now)
                        .orElseThrow(() -> new BusinessRuleViolationException(
                                "Failed to release reserved stock for item " + reservation.inventoryItemId()));
                adjustmentRepository.save(InventoryAdjustment.record(
                        reservation.inventoryItemId(),
                        reservation.locationId(),
                        InventoryField.RESERVED,
                        -released,
                        updated.reservedQuantity(),
                        AdjustmentReason.RELEASED,
                        "RESERVATION_RELEASE",
                        command.referenceId(),
                        command.note(),
                        actor,
                        now
                ));
                outboxPort.publish("InventoryReleased", reservation.id().value(), Map.of(
                        "reservationId", reservation.id().toString(),
                        "inventoryItemId", reservation.inventoryItemId().toString(),
                        "locationId", reservation.locationId().toString(),
                        "quantity", released,
                        "referenceId", command.referenceId()
                ));
            }
        }
    }

    @Override
    @Transactional
    public Reservation releaseById(ReservationId reservationId, String note) {
        Reservation reservation = getReservation(reservationId);
        Instant now = clock.now();
        String actor = currentUser.currentActor();
        int released = reservation.release(now);
        Reservation saved = reservationRepository.save(reservation);
        if (released > 0) {
            InventoryLevel updated = levelRepository.releaseAtomic(
                    saved.inventoryItemId(), saved.locationId(), released, now)
                    .orElseThrow(() -> new BusinessRuleViolationException(
                            "Failed to release reserved stock for reservation " + reservationId));
            adjustmentRepository.save(InventoryAdjustment.record(
                    saved.inventoryItemId(),
                    saved.locationId(),
                    InventoryField.RESERVED,
                    -released,
                    updated.reservedQuantity(),
                    AdjustmentReason.RELEASED,
                    "RESERVATION_RELEASE",
                    saved.referenceId() != null ? saved.referenceId() : saved.id().toString(),
                    note,
                    actor,
                    now
            ));
            outboxPort.publish("InventoryReleased", saved.id().value(), Map.of(
                    "reservationId", saved.id().toString(),
                    "inventoryItemId", saved.inventoryItemId().toString(),
                    "locationId", saved.locationId().toString(),
                    "quantity", released
            ));
        }
        return saved;
    }

    @Override
    @Transactional
    public Reservation fulfill(FulfillReservationCommand command) {
        if (isDuplicate("FULFILL_" + command.reservationId(), command.referenceId(),
                command.reservationId() + ":" + command.quantity())) {
            return getReservation(command.reservationId());
        }
        Instant now = clock.now();
        String actor = currentUser.currentActor();
        Reservation reservation = getReservation(command.reservationId());
        reservation.fulfill(command.quantity(), now);
        Reservation saved = reservationRepository.save(reservation);

        InventoryLevel updated = levelRepository.fulfillAtomic(
                saved.inventoryItemId(), saved.locationId(), command.quantity(), now)
                .orElseThrow(() -> new BusinessRuleViolationException(
                        "Cannot fulfill quantity " + command.quantity() + " from inventory level"));

        String refId = command.referenceId() != null ? command.referenceId() : saved.id().toString();
        adjustmentRepository.save(InventoryAdjustment.record(
                saved.inventoryItemId(),
                saved.locationId(),
                InventoryField.STOCKED,
                -command.quantity(),
                updated.stockedQuantity(),
                AdjustmentReason.FULFILLED,
                "FULFILLMENT",
                refId,
                command.note(),
                actor,
                now
        ));
        adjustmentRepository.save(InventoryAdjustment.record(
                saved.inventoryItemId(),
                saved.locationId(),
                InventoryField.RESERVED,
                -command.quantity(),
                updated.reservedQuantity(),
                AdjustmentReason.FULFILLED,
                "FULFILLMENT",
                refId,
                command.note(),
                actor,
                now
        ));
        outboxPort.publish("InventoryFulfilled", saved.id().value(), Map.of(
                "reservationId", saved.id().toString(),
                "inventoryItemId", saved.inventoryItemId().toString(),
                "locationId", saved.locationId().toString(),
                "quantity", command.quantity(),
                "status", saved.status().name()
        ));
        return saved;
    }

    @Override
    @Transactional
    public void settle(SettleStockCommand command) {
        if (command.lines() == null || command.lines().isEmpty()) {
            throw new BusinessRuleViolationException("Settle lines must not be empty");
        }
        if (isDuplicate("SETTLE_" + command.action(), command.referenceId(), canonicalSettlePayload(command))) {
            return;
        }
        Instant now = clock.now();
        String actor = currentUser.currentActor();
        List<Reservation> openReservations = command.referenceId() != null
                ? reservationRepository.findOpenByReferenceId(command.referenceId())
                : List.of();

        switch (command.action()) {
            case RELEASED -> {
                if (!openReservations.isEmpty()) {
                    for (Reservation reservation : openReservations) {
                        int released = reservation.release(now);
                        reservationRepository.save(reservation);
                        if (released > 0) {
                            InventoryLevel updated = levelRepository.releaseAtomic(
                                    reservation.inventoryItemId(), reservation.locationId(), released, now)
                                    .orElseThrow(() -> new BusinessRuleViolationException("Failed to release stock"));
                            adjustmentRepository.save(InventoryAdjustment.record(
                                    reservation.inventoryItemId(), reservation.locationId(), InventoryField.RESERVED,
                                    -released, updated.reservedQuantity(), AdjustmentReason.RELEASED,
                                    "SETTLE_RELEASE", command.referenceId(), null, actor, now));
                        }
                    }
                } else {
                    StockLocation defaultLoc = resolveActiveLocation(null);
                    for (Map.Entry<InventoryItemId, Integer> entry : aggregateSettleLines(command.lines()).entrySet()) {
                        InventoryLevel updated = levelRepository.releaseAtomic(
                                entry.getKey(), defaultLoc.id(), entry.getValue(), now)
                                .orElseThrow(() -> new BusinessRuleViolationException("Failed to release stock"));
                        adjustmentRepository.save(InventoryAdjustment.record(
                                entry.getKey(), defaultLoc.id(), InventoryField.RESERVED,
                                -entry.getValue(), updated.reservedQuantity(), AdjustmentReason.RELEASED,
                                "SETTLE_RELEASE", command.referenceId(), null, actor, now));
                    }
                }
            }
            case CONSUMED -> {
                if (!openReservations.isEmpty()) {
                    for (Reservation reservation : openReservations) {
                        int qty = reservation.remainingQuantity();
                        if (qty > 0) {
                            reservation.fulfill(qty, now);
                            reservationRepository.save(reservation);
                            InventoryLevel updated = levelRepository.fulfillAtomic(
                                    reservation.inventoryItemId(), reservation.locationId(), qty, now)
                                    .orElseThrow(() -> new BusinessRuleViolationException("Failed to consume stock"));
                            adjustmentRepository.save(InventoryAdjustment.record(
                                    reservation.inventoryItemId(), reservation.locationId(), InventoryField.STOCKED,
                                    -qty, updated.stockedQuantity(), AdjustmentReason.FULFILLED,
                                    "SETTLE_CONSUME", command.referenceId(), null, actor, now));
                            adjustmentRepository.save(InventoryAdjustment.record(
                                    reservation.inventoryItemId(), reservation.locationId(), InventoryField.RESERVED,
                                    -qty, updated.reservedQuantity(), AdjustmentReason.FULFILLED,
                                    "SETTLE_CONSUME", command.referenceId(), null, actor, now));
                        }
                    }
                } else {
                    StockLocation defaultLoc = resolveActiveLocation(null);
                    for (Map.Entry<InventoryItemId, Integer> entry : aggregateSettleLines(command.lines()).entrySet()) {
                        InventoryLevel updated = levelRepository.fulfillAtomic(
                                entry.getKey(), defaultLoc.id(), entry.getValue(), now)
                                .orElseThrow(() -> new BusinessRuleViolationException("Failed to consume stock"));
                        adjustmentRepository.save(InventoryAdjustment.record(
                                entry.getKey(), defaultLoc.id(), InventoryField.STOCKED,
                                -entry.getValue(), updated.stockedQuantity(), AdjustmentReason.FULFILLED,
                                "SETTLE_CONSUME", command.referenceId(), null, actor, now));
                        adjustmentRepository.save(InventoryAdjustment.record(
                                entry.getKey(), defaultLoc.id(), InventoryField.RESERVED,
                                -entry.getValue(), updated.reservedQuantity(), AdjustmentReason.FULFILLED,
                                "SETTLE_CONSUME", command.referenceId(), null, actor, now));
                    }
                }
            }
            case RETURNED -> {
                StockLocation defaultLoc = resolveActiveLocation(null);
                for (Map.Entry<InventoryItemId, Integer> entry : aggregateSettleLines(command.lines()).entrySet()) {
                    InventoryLevel updated = levelRepository.restockAtomic(
                            entry.getKey(), defaultLoc.id(), entry.getValue(), now)
                            .orElseThrow(() -> new ResourceNotFoundException("Inventory level not found"));
                    adjustmentRepository.save(InventoryAdjustment.record(
                            entry.getKey(), defaultLoc.id(), InventoryField.STOCKED,
                            entry.getValue(), updated.stockedQuantity(), AdjustmentReason.RETURNED,
                            "SETTLE_RETURN", command.referenceId(), null, actor, now));
                }
            }
        }
        outboxPort.publish("InventorySettled", UUID.randomUUID(), Map.of(
                "referenceId", command.referenceId() != null ? command.referenceId() : "",
                "action", command.action().name()
        ));
    }

    @Override
    @Transactional
    public InventoryLevel restock(RestockCommand command) {
        if (command.quantity() <= 0) {
            throw new BusinessRuleViolationException("Restock quantity must be positive");
        }
        if (isDuplicate("RESTOCK", command.referenceId(),
                command.inventoryItemId() + ":" + command.locationId() + ":" + command.quantity() + ":" + command.sellable())) {
            return levelRepository.findByItemAndLocation(command.inventoryItemId(), command.locationId())
                    .orElseThrow(() -> new ResourceNotFoundException("Inventory level not found"));
        }
        if (!command.sellable()) {
            outboxPort.publish("UnsellableReturnInspected", command.inventoryItemId().value(), Map.of(
                    "inventoryItemId", command.inventoryItemId().toString(),
                    "locationId", command.locationId().toString(),
                    "quantity", command.quantity(),
                    "referenceId", command.referenceId() != null ? command.referenceId() : "",
                    "note", command.note() != null ? command.note() : ""
            ));
            return levelRepository.findByItemAndLocation(command.inventoryItemId(), command.locationId())
                    .orElseThrow(() -> new ResourceNotFoundException("Inventory level not found"));
        }
        Instant now = clock.now();
        InventoryLevel updated = levelRepository.restockAtomic(
                command.inventoryItemId(), command.locationId(), command.quantity(), now)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Inventory level not found for item " + command.inventoryItemId() + " at location " + command.locationId()));

        adjustmentRepository.save(InventoryAdjustment.record(
                command.inventoryItemId(),
                command.locationId(),
                InventoryField.STOCKED,
                command.quantity(),
                updated.stockedQuantity(),
                AdjustmentReason.RETURNED,
                "RESTOCK",
                command.referenceId(),
                command.note(),
                currentUser.currentActor(),
                now
        ));
        outboxPort.publish("InventoryRestocked", updated.id().value(), Map.of(
                "inventoryItemId", command.inventoryItemId().toString(),
                "locationId", command.locationId().toString(),
                "quantity", command.quantity()
        ));
        return updated;
    }

    @Override
    @Transactional
    public Reservation updateManualReservation(UpdateManualReservationCommand command) {
        Reservation reservation = getReservation(command.reservationId());
        Instant now = clock.now();
        int delta = reservation.updateManualQuantity(command.newQuantity(), command.description(), now);
        Reservation saved = reservationRepository.save(reservation);

        if (delta > 0) {
            InventoryLevel updated = levelRepository.reserveAtomic(
                    saved.inventoryItemId(), saved.locationId(), delta, saved.allowBackorder(), now)
                    .orElseThrow(() -> new InsufficientStockException("Insufficient stock to increase reservation"));
            adjustmentRepository.save(InventoryAdjustment.record(
                    saved.inventoryItemId(), saved.locationId(), InventoryField.RESERVED,
                    delta, updated.reservedQuantity(), AdjustmentReason.MANUAL_ADJUSTMENT,
                    "MANUAL_RESERVATION_EDIT", saved.id().toString(), command.note(), currentUser.currentActor(), now));
            publishStockAlertsIfNeeded(updated);
        } else if (delta < 0) {
            InventoryLevel updated = levelRepository.releaseAtomic(
                    saved.inventoryItemId(), saved.locationId(), -delta, now)
                    .orElseThrow(() -> new BusinessRuleViolationException("Failed to decrease reservation"));
            adjustmentRepository.save(InventoryAdjustment.record(
                    saved.inventoryItemId(), saved.locationId(), InventoryField.RESERVED,
                    delta, updated.reservedQuantity(), AdjustmentReason.MANUAL_ADJUSTMENT,
                    "MANUAL_RESERVATION_EDIT", saved.id().toString(), command.note(), currentUser.currentActor(), now));
        }
        return saved;
    }

    @Override
    @Transactional
    public int expireOverdueReservations() {
        Instant now = clock.now();
        List<Reservation> expired = reservationRepository.findExpiredOpenReservations(now);
        int count = 0;
        for (Reservation reservation : expired) {
            int released = reservation.expire(now);
            reservationRepository.save(reservation);
            if (released > 0) {
                InventoryLevel updated = levelRepository.releaseAtomic(
                        reservation.inventoryItemId(), reservation.locationId(), released, now)
                        .orElseThrow(() -> new BusinessRuleViolationException(
                                "Failed to release expired reservation " + reservation.id()));
                adjustmentRepository.save(InventoryAdjustment.record(
                        reservation.inventoryItemId(),
                        reservation.locationId(),
                        InventoryField.RESERVED,
                        -released,
                        updated.reservedQuantity(),
                        AdjustmentReason.EXPIRED,
                        "RESERVATION_EXPIRY",
                        reservation.id().toString(),
                        "Expired at " + now,
                        "SYSTEM_SCHEDULER",
                        now
                ));
                outboxPort.publish("ReservationExpired", reservation.id().value(), Map.of(
                        "reservationId", reservation.id().toString(),
                        "inventoryItemId", reservation.inventoryItemId().toString(),
                        "locationId", reservation.locationId().toString(),
                        "releasedQuantity", released,
                        "referenceId", reservation.referenceId() != null ? reservation.referenceId() : ""
                ));
            }
            count++;
        }
        return count;
    }

    @Override
    public List<Reservation> listByReferenceId(String referenceId) {
        return reservationRepository.findByReferenceId(referenceId);
    }

    @Override
    public Reservation getReservation(ReservationId reservationId) {
        return reservationRepository.findById(reservationId)
                .orElseThrow(() -> new ResourceNotFoundException("Reservation not found: " + reservationId));
    }

    private StockLocation resolveActiveLocation(StockLocationId locationId) {
        StockLocation location = locationId != null
                ? locationRepository.findById(locationId)
                        .orElseThrow(() -> new ResourceNotFoundException("Stock location not found: " + locationId))
                : locationRepository.findDefault()
                        .orElseThrow(() -> new ResourceNotFoundException("No default stock location configured"));
        location.ensureUsableForStockOperations();
        return location;
    }

    private List<ResolvedTarget> resolveTargets(String targetId, int requestedQuantity) {
        UUID uuid;
        try {
            uuid = UUID.fromString(targetId);
        } catch (IllegalArgumentException e) {
            throw new BusinessRuleViolationException("Invalid target UUID: " + targetId);
        }
        List<VariantInventoryItem> links = variantLinkRepository.findByVariantId(VariantId.of(uuid));
        if (!links.isEmpty()) {
            return links.stream()
                    .map(link -> new ResolvedTarget(
                            link.inventoryItemId(),
                            Math.multiplyExact(requestedQuantity, link.requiredQuantity())))
                    .toList();
        }
        InventoryItemId itemId = new InventoryItemId(uuid);
        if (itemRepository.findById(itemId).isPresent()) {
            return List.of(new ResolvedTarget(itemId, requestedQuantity));
        }
        throw new ResourceNotFoundException("No inventory item or variant link found for id: " + targetId);
    }

    private Map<InventoryItemId, Integer> aggregateSettleLines(List<SettleLine> lines) {
        Map<InventoryItemId, Integer> aggregated = new LinkedHashMap<>();
        for (SettleLine line : lines) {
            if (line.quantity() <= 0) {
                throw new BusinessRuleViolationException("Settle quantity must be positive");
            }
            for (ResolvedTarget target : resolveTargets(line.targetId(), line.quantity())) {
                aggregated.merge(target.itemId(), target.quantity(), Math::addExact);
            }
        }
        return aggregated.entrySet().stream()
                .sorted(Map.Entry.comparingByKey(Comparator.comparing(id -> id.value().toString())))
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        Map.Entry::getValue,
                        Integer::sum,
                        LinkedHashMap::new
                ));
    }

    private RuntimeException failReserve(InventoryItemId itemId, StockLocationId locationId) {
        if (levelRepository.findByItemAndLocation(itemId, locationId).isEmpty()) {
            return new ResourceNotFoundException(
                    "Inventory level not found for item " + itemId + " at location " + locationId);
        }
        return new InsufficientStockException(
                "Insufficient available stock for item " + itemId + " at location " + locationId);
    }

    private boolean isDuplicate(String operation, String referenceId, String canonicalPayload) {
        if (referenceId == null || referenceId.isBlank()) {
            return false;
        }
        return idempotencyPort.checkAndRecord(operation, referenceId, PayloadHasher.sha256(canonicalPayload));
    }

    private String canonicalReservePayload(StockLocationId locationId, ReserveStockCommand command) {
        String lines = command.lines().stream()
                .map(l -> l.targetId() + ":" + l.quantity() + ":" + (l.lineItemId() != null ? l.lineItemId() : ""))
                .collect(Collectors.joining(","));
        return locationId + "|" + command.allowBackorder() + "|" + lines;
    }

    private String canonicalSettlePayload(SettleStockCommand command) {
        String lines = command.lines().stream()
                .map(l -> l.targetId() + ":" + l.quantity())
                .collect(Collectors.joining(","));
        return command.action() + "|" + lines;
    }

    private void publishStockAlertsIfNeeded(InventoryLevel level) {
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

    private record ResolvedTarget(InventoryItemId itemId, int quantity) {}
}

