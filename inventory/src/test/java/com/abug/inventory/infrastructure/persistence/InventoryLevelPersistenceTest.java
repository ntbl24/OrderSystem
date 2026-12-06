package com.abug.inventory.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.abug.inventory.application.port.out.InventoryLevelRepository;
import com.abug.inventory.domain.model.InventoryLevel;
import com.abug.inventory.domain.valueobject.InventoryItemId;
import com.abug.inventory.domain.valueobject.StockLocationId;
import com.abug.inventory.infrastructure.persistence.adapter.JpaInventoryLevelAdapter;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

@DataJpaTest
@Import(JpaInventoryLevelAdapter.class)
class InventoryLevelPersistenceTest {
    private static final Instant NOW = Instant.parse("2026-12-05T10:00:00Z");

    @Autowired
    private InventoryLevelRepository levelRepository;

    @Test
    void reserveAtomic_whenConcurrentRequestsExceedStock_shouldAllowFirstAndRejectSecond() {
        // Given
        InventoryItemId itemId = InventoryItemId.generate();
        StockLocationId locationId = StockLocationId.generate();
        levelRepository.save(InventoryLevel.create(itemId, locationId, 10, 0, 2, NOW));

        // When
        Optional<InventoryLevel> first = levelRepository.reserveAtomic(itemId, locationId, 7, false, NOW);
        Optional<InventoryLevel> second = levelRepository.reserveAtomic(itemId, locationId, 7, false, NOW);

        // Then
        assertThat(first).isPresent();
        assertThat(first.get().reservedQuantity()).isEqualTo(7);
        assertThat(first.get().availableQuantity()).isEqualTo(3);
        assertThat(second).isEmpty();
    }

    @Test
    void fulfillAndReleaseAtomic_shouldUpdateQuantitiesAtomically() {
        // Given
        InventoryItemId itemId = InventoryItemId.generate();
        StockLocationId locationId = StockLocationId.generate();
        levelRepository.save(InventoryLevel.create(itemId, locationId, 100, 0, 10, NOW));
        levelRepository.reserveAtomic(itemId, locationId, 20, false, NOW);

        // When
        Optional<InventoryLevel> fulfilled = levelRepository.fulfillAtomic(itemId, locationId, 5, NOW);
        Optional<InventoryLevel> released = levelRepository.releaseAtomic(itemId, locationId, 5, NOW);

        // Then
        assertThat(fulfilled).isPresent();
        assertThat(fulfilled.get().stockedQuantity()).isEqualTo(95);
        assertThat(fulfilled.get().reservedQuantity()).isEqualTo(15);

        assertThat(released).isPresent();
        assertThat(released.get().stockedQuantity()).isEqualTo(95);
        assertThat(released.get().reservedQuantity()).isEqualTo(10);
        assertThat(released.get().availableQuantity()).isEqualTo(85);
    }
}

