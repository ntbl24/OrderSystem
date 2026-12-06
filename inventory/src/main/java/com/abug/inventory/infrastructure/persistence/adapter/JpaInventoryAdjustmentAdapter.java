package com.abug.inventory.infrastructure.persistence.adapter;

import com.abug.inventory.application.port.out.InventoryAdjustmentRepository;
import com.abug.inventory.domain.model.InventoryAdjustment;
import com.abug.inventory.domain.valueobject.InventoryAdjustmentId;
import com.abug.inventory.domain.valueobject.InventoryItemId;
import com.abug.inventory.domain.valueobject.StockLocationId;
import com.abug.inventory.infrastructure.persistence.entity.InventoryAdjustmentEntity;
import com.abug.inventory.infrastructure.persistence.jpa.InventoryAdjustmentJpaRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class JpaInventoryAdjustmentAdapter implements InventoryAdjustmentRepository {
    private final InventoryAdjustmentJpaRepository jpaRepository;

    @Override
    public InventoryAdjustment save(InventoryAdjustment adjustment) {
        InventoryAdjustmentEntity entity = new InventoryAdjustmentEntity(
                adjustment.id().value(),
                adjustment.inventoryItemId().value(),
                adjustment.locationId().value(),
                adjustment.field(),
                adjustment.delta(),
                adjustment.quantityAfter(),
                adjustment.reason(),
                adjustment.referenceType(),
                adjustment.referenceId(),
                adjustment.note(),
                adjustment.createdBy(),
                adjustment.createdAt()
        );
        return toDomain(jpaRepository.saveAndFlush(entity));
    }

    @Override
    public List<InventoryAdjustment> findByItemId(InventoryItemId itemId) {
        return jpaRepository.findByInventoryItemIdOrderByCreatedAtDesc(itemId.value())
                .stream().map(this::toDomain).toList();
    }

    @Override
    public List<InventoryAdjustment> findByItemAndLocation(InventoryItemId itemId, StockLocationId locationId) {
        return jpaRepository.findByInventoryItemIdAndLocationIdOrderByCreatedAtDesc(itemId.value(), locationId.value())
                .stream().map(this::toDomain).toList();
    }

    @Override
    public List<InventoryAdjustment> findByReferenceId(String referenceId) {
        return jpaRepository.findByReferenceIdOrderByCreatedAtDesc(referenceId)
                .stream().map(this::toDomain).toList();
    }

    private InventoryAdjustment toDomain(InventoryAdjustmentEntity e) {
        return InventoryAdjustment.reconstitute(
                new InventoryAdjustmentId(e.getId()),
                new InventoryItemId(e.getInventoryItemId()),
                new StockLocationId(e.getLocationId()),
                e.getField(),
                e.getDelta(),
                e.getQuantityAfter(),
                e.getReason(),
                e.getReferenceType(),
                e.getReferenceId(),
                e.getNote(),
                e.getCreatedBy(),
                e.getCreatedAt()
        );
    }
}

