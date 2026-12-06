package com.abug.inventory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.abug.inventory.application.port.in.AvailabilityQueryUseCase;
import com.abug.inventory.application.port.in.InventoryAdjustmentUseCase;
import com.abug.inventory.application.port.in.InventoryItemUseCase;
import com.abug.inventory.application.port.in.InventoryLevelUseCase;
import com.abug.inventory.application.port.in.ReservationUseCase;
import com.abug.inventory.application.port.in.StockLocationUseCase;
import com.abug.inventory.application.port.out.InventoryAdjustmentRepository;
import com.abug.inventory.domain.exception.ConflictException;
import com.abug.inventory.domain.exception.InsufficientStockException;
import com.abug.inventory.domain.model.InventoryItem;
import com.abug.inventory.domain.model.InventoryLevel;
import com.abug.inventory.domain.model.Reservation;
import com.abug.inventory.domain.model.StockLocation;
import com.abug.inventory.domain.valueobject.Address;
import com.abug.inventory.domain.valueobject.ReservationStatus;
import com.abug.inventory.domain.valueobject.UnitOfMeasure;
import com.abug.inventory.domain.valueobject.VariantId;
import com.abug.inventory.infrastructure.persistence.jpa.InventoryOutboxJpaRepository;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class InventoryIntegrationTest {

    @Autowired private StockLocationUseCase locationUseCase;
    @Autowired private InventoryItemUseCase itemUseCase;
    @Autowired private InventoryLevelUseCase levelUseCase;
    @Autowired private InventoryAdjustmentUseCase adjustmentUseCase;
    @Autowired private ReservationUseCase reservationUseCase;
    @Autowired private AvailabilityQueryUseCase availabilityQueryUseCase;
    @Autowired private InventoryAdjustmentRepository adjustmentRepository;
    @Autowired private InventoryOutboxJpaRepository outboxRepository;

    @Test
    void fullInventoryLifecycle_shouldMaintainQuantitiesLedgerIdempotencyAndOutbox() {
        // 1. Create default StockLocation
        StockLocation warehouse = locationUseCase.createLocation(new StockLocationUseCase.CreateLocationCommand(
                "Kho Ha Noi", new Address("1 Pho Hue", "Ha Noi", "HN", "VN", "100000"), true));
        assertThat(warehouse.isDefault()).isTrue();

        // 2. Create InventoryItem linked to a Catalog Variant
        VariantId variantId = VariantId.of(java.util.UUID.randomUUID());
        InventoryItem item = itemUseCase.createItem(new InventoryItemUseCase.CreateItemCommand(
                "TSHIRT-BLK-M", "Ao thun den M", true, UnitOfMeasure.EACH, variantId, 1));

        // 3. Activate InventoryLevel with 100 stocked, lowStockThreshold = 10
        InventoryLevel level = levelUseCase.activateLevel(new InventoryLevelUseCase.ActivateLevelCommand(
                item.id(), warehouse.id(), 100, 20, 10, "Initial stock"));
        assertThat(level.availableQuantity()).isEqualTo(100);

        // 4. Check storefront availability (incoming 20 must NOT be included)
        var summary = availabilityQueryUseCase.checkVariantAvailability(variantId, null);
        assertThat(summary.available()).isTrue();
        assertThat(summary.maxSellableQuantity()).isEqualTo(100);

        // 5. Reserve 15 units for order-1001
        List<Reservation> reserved = reservationUseCase.reserve(new ReservationUseCase.ReserveStockCommand(
                "order-1001", null, false, Instant.now().plusSeconds(3600), "Order 1001",
                List.of(new ReservationUseCase.ReserveLine(variantId.toString(), 15, "line-1"))));
        assertThat(reserved).hasSize(1);
        assertThat(levelUseCase.getLevel(item.id(), warehouse.id()).availableQuantity()).isEqualTo(85);

        // 6. Idempotent retry with same referenceId + payload must NOT double-reserve
        List<Reservation> retried = reservationUseCase.reserve(new ReservationUseCase.ReserveStockCommand(
                "order-1001", null, false, Instant.now().plusSeconds(3600), "Order 1001",
                List.of(new ReservationUseCase.ReserveLine(variantId.toString(), 15, "line-1"))));
        assertThat(retried).hasSize(1);
        assertThat(levelUseCase.getLevel(item.id(), warehouse.id()).reservedQuantity()).isEqualTo(15);

        // 7. Same referenceId with different quantity must throw ConflictException
        assertThatThrownBy(() -> reservationUseCase.reserve(new ReservationUseCase.ReserveStockCommand(
                "order-1001", null, false, Instant.now().plusSeconds(3600), "Order 1001",
                List.of(new ReservationUseCase.ReserveLine(variantId.toString(), 20, "line-1")))))
                .isInstanceOf(ConflictException.class);

        // 8. Reserving more than available (86 > 85) must throw InsufficientStockException
        assertThatThrownBy(() -> reservationUseCase.reserve(new ReservationUseCase.ReserveStockCommand(
                "order-1002", null, false, null, "Order 1002",
                List.of(new ReservationUseCase.ReserveLine(variantId.toString(), 86, "line-2")))))
                .isInstanceOf(InsufficientStockException.class);

        // 9. Partial fulfill 5 units -> stocked=95, reserved=10, available=85
        Reservation fulfilled = reservationUseCase.fulfill(new ReservationUseCase.FulfillReservationCommand(
                reserved.get(0).id(), 5, "fulfill-1", "Shipped 5"));
        assertThat(fulfilled.status()).isEqualTo(ReservationStatus.PARTIALLY_FULFILLED);
        assertThat(fulfilled.remainingQuantity()).isEqualTo(10);

        InventoryLevel afterFulfill = levelUseCase.getLevel(item.id(), warehouse.id());
        assertThat(afterFulfill.stockedQuantity()).isEqualTo(95);
        assertThat(afterFulfill.reservedQuantity()).isEqualTo(10);

        // 10. Release remaining 10 by referenceId (twice to verify idempotency)
        reservationUseCase.releaseByReference(new ReservationUseCase.ReleaseByReferenceCommand("order-1001", "Cancel"));
        reservationUseCase.releaseByReference(new ReservationUseCase.ReleaseByReferenceCommand("order-1001", "Cancel"));

        InventoryLevel afterRelease = levelUseCase.getLevel(item.id(), warehouse.id());
        assertThat(afterRelease.stockedQuantity()).isEqualTo(95);
        assertThat(afterRelease.reservedQuantity()).isZero();
        assertThat(afterRelease.availableQuantity()).isEqualTo(95);

        // 11. Receive 5 more -> stocked=100, and check ledger + outbox
        adjustmentUseCase.receiveStock(new InventoryAdjustmentUseCase.ReceiveStockCommand(
                item.id(), warehouse.id(), 5, "po-001", "Restock PO"));
        assertThat(levelUseCase.getLevel(item.id(), warehouse.id()).stockedQuantity()).isEqualTo(100);
        assertThat(adjustmentRepository.findByItemAndLocation(item.id(), warehouse.id())).hasSizeGreaterThanOrEqualTo(6);
        assertThat(outboxRepository.findTop100ByPublishedAtIsNullOrderByCreatedAtAsc()).isNotEmpty();
    }
}

