package com.abug.fulfillment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.abug.fulfillment.domain.model.FulfillmentOrderStatus;
import com.abug.fulfillment.infrastructure.persistence.entity.FulfillmentOrderEntity;
import com.abug.fulfillment.infrastructure.persistence.repository.FulfillmentOrderJpaRepository;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;

@DataJpaTest
class FulfillmentRepositoryTest {

    @Autowired
    private FulfillmentOrderJpaRepository fulfillmentOrderRepository;

    @Test
    void save_whenSameOrderDifferentLocations_shouldAllowMultipleFulfillmentOrders() {
        // Given
        UUID orderId = UUID.randomUUID();
        UUID loc1 = UUID.randomUUID();
        UUID loc2 = UUID.randomUUID();

        FulfillmentOrderEntity fo1 = FulfillmentOrderEntity.create(
                orderId, "ORD-1", UUID.randomUUID(), FulfillmentOrderStatus.OPEN,
                loc1, "WH-1", "Warehouse 1", UUID.randomUUID(), null, "STD", "Standard",
                15000L, "VND", UUID.randomUUID(), Instant.now(), null);
        FulfillmentOrderEntity fo2 = FulfillmentOrderEntity.create(
                orderId, "ORD-1", UUID.randomUUID(), FulfillmentOrderStatus.OPEN,
                loc2, "WH-2", "Warehouse 2", UUID.randomUUID(), null, "STD", "Standard",
                15000L, "VND", UUID.randomUUID(), Instant.now(), null);

        // When
        fulfillmentOrderRepository.saveAndFlush(fo1);
        fulfillmentOrderRepository.saveAndFlush(fo2);

        // Then
        assertThat(fulfillmentOrderRepository.findByOrderId(orderId)).hasSize(2);
    }

    @Test
    void save_whenSameOrderAndSameLocation_shouldViolateUniqueConstraint() {
        // Given
        UUID orderId = UUID.randomUUID();
        UUID loc1 = UUID.randomUUID();

        FulfillmentOrderEntity fo1 = FulfillmentOrderEntity.create(
                orderId, "ORD-2", UUID.randomUUID(), FulfillmentOrderStatus.OPEN,
                loc1, "WH-1", "Warehouse 1", UUID.randomUUID(), null, "STD", "Standard",
                20000L, "VND", UUID.randomUUID(), Instant.now(), null);
        FulfillmentOrderEntity fo2 = FulfillmentOrderEntity.create(
                orderId, "ORD-2", UUID.randomUUID(), FulfillmentOrderStatus.OPEN,
                loc1, "WH-1", "Warehouse 1", UUID.randomUUID(), null, "STD", "Standard",
                20000L, "VND", UUID.randomUUID(), Instant.now(), null);

        fulfillmentOrderRepository.saveAndFlush(fo1);

        // When / Then
        assertThatThrownBy(() -> fulfillmentOrderRepository.saveAndFlush(fo2))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}

