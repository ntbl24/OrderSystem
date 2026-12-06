package com.abug.inventory.infrastructure.persistence.adapter;

import com.abug.inventory.application.port.out.InventoryItemRepository;
import com.abug.inventory.domain.model.InventoryItem;
import com.abug.inventory.domain.valueobject.InventoryItemId;
import com.abug.inventory.infrastructure.persistence.entity.InventoryItemEntity;
import com.abug.inventory.infrastructure.persistence.jpa.InventoryItemJpaRepository;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class JpaInventoryItemAdapter implements InventoryItemRepository {
    private final InventoryItemJpaRepository jpaRepository;

    @Override
    public InventoryItem save(InventoryItem item) {
        InventoryItemEntity entity = jpaRepository.findById(item.id().value())
                .map(existing -> {
                    existing.updateFrom(
                            item.sku(),
                            item.title(),
                            item.requiresShipping(),
                            item.unitOfMeasure(),
                            item.updatedAt()
                    );
                    return existing;
                })
                .orElseGet(() -> new InventoryItemEntity(
                        item.id().value(),
                        item.sku(),
                        item.title(),
                        item.requiresShipping(),
                        item.unitOfMeasure(),
                        item.version(),
                        item.createdAt(),
                        item.updatedAt()
                ));
        return toDomain(jpaRepository.saveAndFlush(entity));
    }

    @Override
    public Optional<InventoryItem> findById(InventoryItemId id) {
        return jpaRepository.findById(id.value()).map(this::toDomain);
    }

    @Override
    public Optional<InventoryItem> findBySku(String sku) {
        return jpaRepository.findBySku(sku).map(this::toDomain);
    }

    @Override
    public List<InventoryItem> findAll() {
        return jpaRepository.findAll().stream().map(this::toDomain).toList();
    }

    @Override
    public boolean existsBySku(String sku) {
        return jpaRepository.existsBySku(sku);
    }

    private InventoryItem toDomain(InventoryItemEntity e) {
        return InventoryItem.reconstitute(
                new InventoryItemId(e.getId()),
                e.getSku(),
                e.getTitle(),
                e.isRequiresShipping(),
                e.getUnitOfMeasure(),
                e.getVersion(),
                e.getCreatedAt(),
                e.getUpdatedAt()
        );
    }
}

