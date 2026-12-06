package com.abug.inventory.application.usecase;

import com.abug.inventory.application.port.out.InventoryLevelRepository;
import com.abug.inventory.application.port.out.OutboxPort;
import com.abug.inventory.application.port.out.ReservationRepository;
import com.abug.inventory.domain.model.InventoryLevel;
import com.abug.inventory.domain.model.Reservation;
import com.abug.inventory.domain.valueobject.InventoryItemId;
import com.abug.inventory.domain.valueobject.StockLocationId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class InventoryReconciliationService {
    private static final Logger log = LoggerFactory.getLogger(InventoryReconciliationService.class);

    private final InventoryLevelRepository levelRepository;
    private final ReservationRepository reservationRepository;
    private final OutboxPort outboxPort;

    @Transactional
    public List<ReconciliationMismatch> reconcileAll() {
        List<Reservation> openReservations = reservationRepository.findAllOpen();
        Map<ItemLocationKey, Integer> expectedReserved = new HashMap<>();
        for (Reservation reservation : openReservations) {
            expectedReserved.merge(
                    new ItemLocationKey(reservation.inventoryItemId(), reservation.locationId()),
                    reservation.remainingQuantity(),
                    Math::addExact
            );
        }

        List<ReconciliationMismatch> mismatches = new ArrayList<>();
        for (InventoryLevel level : levelRepository.findAll()) {
            int expected = expectedReserved.getOrDefault(
                    new ItemLocationKey(level.inventoryItemId(), level.locationId()), 0);
            if (level.reservedQuantity() != expected) {
                ReconciliationMismatch mismatch = new ReconciliationMismatch(
                        level.inventoryItemId(),
                        level.locationId(),
                        level.reservedQuantity(),
                        expected
                );
                mismatches.add(mismatch);
                log.warn("Inventory reconciliation mismatch for item {} at location {}: level.reserved={}, activeReservations={}",
                        level.inventoryItemId(), level.locationId(), level.reservedQuantity(), expected);
                outboxPort.publish("InventoryReconciliationMismatch", level.id().value(), Map.of(
                        "inventoryItemId", level.inventoryItemId().toString(),
                        "locationId", level.locationId().toString(),
                        "levelReservedQuantity", level.reservedQuantity(),
                        "expectedReservedQuantity", expected
                ));
            }
        }
        return mismatches;
    }

    private record ItemLocationKey(InventoryItemId itemId, StockLocationId locationId) {}

    public record ReconciliationMismatch(
            InventoryItemId inventoryItemId,
            StockLocationId locationId,
            int levelReservedQuantity,
            int expectedReservedQuantity
    ) {}
}

