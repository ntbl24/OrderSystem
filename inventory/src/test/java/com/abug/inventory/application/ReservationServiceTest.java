package com.abug.inventory.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
import com.abug.inventory.application.usecase.ReservationService;
import com.abug.inventory.domain.model.InventoryLevel;
import com.abug.inventory.domain.model.Reservation;
import com.abug.inventory.domain.model.StockLocation;
import com.abug.inventory.domain.model.VariantInventoryItem;
import com.abug.inventory.domain.valueobject.Address;
import com.abug.inventory.domain.valueobject.InventoryItemId;
import com.abug.inventory.domain.valueobject.ReservationStatus;
import com.abug.inventory.domain.valueobject.StockLocationId;
import com.abug.inventory.domain.valueobject.VariantId;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ReservationServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-05T10:00:00Z");

    @Mock private ReservationRepository reservationRepository;
    @Mock private InventoryLevelRepository levelRepository;
    @Mock private InventoryItemRepository itemRepository;
    @Mock private VariantInventoryItemRepository variantLinkRepository;
    @Mock private StockLocationRepository locationRepository;
    @Mock private InventoryAdjustmentRepository adjustmentRepository;
    @Mock private IdempotencyPort idempotencyPort;
    @Mock private OutboxPort outboxPort;
    @Mock private CurrentUserPort currentUser;
    @Mock private ClockPort clock;

    @InjectMocks
    private ReservationService reservationService;

    @BeforeEach
    void setUp() {
        when(clock.now()).thenReturn(NOW);
    }

    @Test
    void reserve_whenVariantLinkedWithRequiredQuantityTwo_shouldMultiplyReserveQuantity() {
        // Given
        VariantId variantId = VariantId.of(UUID.randomUUID());
        InventoryItemId itemId = InventoryItemId.generate();
        StockLocation location = StockLocation.create("Default", Address.empty(), true, NOW);
        when(locationRepository.findDefault()).thenReturn(Optional.of(location));
        when(currentUser.currentActor()).thenReturn("buyer-1");
        when(idempotencyPort.checkAndRecord(eq("RESERVE"), eq("order-1"), any())).thenReturn(false);
        when(variantLinkRepository.findByVariantId(variantId))
                .thenReturn(List.of(VariantInventoryItem.link(variantId, itemId, 2)));

        InventoryLevel updatedLevel = InventoryLevel.create(itemId, location.id(), 20, 0, 2, NOW);
        updatedLevel.reserve(6, false, NOW);
        when(levelRepository.reserveAtomic(itemId, location.id(), 6, false, NOW))
                .thenReturn(Optional.of(updatedLevel));
        when(reservationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        // When
        List<Reservation> result = reservationService.reserve(new ReservationUseCase.ReserveStockCommand(
                "order-1", null, false, null, "Bundle test",
                List.of(new ReservationUseCase.ReserveLine(variantId.toString(), 3, "line-1"))));

        // Then
        assertThat(result).hasSize(1);
        assertThat(result.get(0).quantity()).isEqualTo(6);
        verify(levelRepository).reserveAtomic(itemId, location.id(), 6, false, NOW);
    }

    @Test
    void expireOverdueReservations_shouldReleaseReservedQuantityAndMarkExpired() {
        // Given
        InventoryItemId itemId = InventoryItemId.generate();
        StockLocationId locationId = StockLocationId.generate();
        Reservation overdue = Reservation.create(
                itemId, locationId, 4, "line-1", "order-99", "expiring",
                false, "buyer-1", NOW.minusSeconds(30), NOW.minusSeconds(300));
        when(reservationRepository.findExpiredOpenReservations(NOW)).thenReturn(List.of(overdue));
        when(reservationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        InventoryLevel afterRelease = InventoryLevel.create(itemId, locationId, 10, 0, 1, NOW);
        when(levelRepository.releaseAtomic(itemId, locationId, 4, NOW)).thenReturn(Optional.of(afterRelease));

        // When
        int expiredCount = reservationService.expireOverdueReservations();

        // Then
        assertThat(expiredCount).isEqualTo(1);
        assertThat(overdue.status()).isEqualTo(ReservationStatus.EXPIRED);
        verify(levelRepository).releaseAtomic(itemId, locationId, 4, NOW);
        verify(adjustmentRepository).save(any());
        verify(outboxPort).publish(eq("ReservationExpired"), eq(overdue.id().value()), any());
    }
}

