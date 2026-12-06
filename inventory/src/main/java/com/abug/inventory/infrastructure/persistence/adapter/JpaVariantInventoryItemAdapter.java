package com.abug.inventory.infrastructure.persistence.adapter;

import com.abug.inventory.application.port.out.VariantInventoryItemRepository;
import com.abug.inventory.domain.model.VariantInventoryItem;
import com.abug.inventory.domain.valueobject.InventoryItemId;
import com.abug.inventory.domain.valueobject.VariantId;
import com.abug.inventory.infrastructure.persistence.entity.VariantInventoryItemEntity;
import com.abug.inventory.infrastructure.persistence.jpa.VariantInventoryItemJpaRepository;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class JpaVariantInventoryItemAdapter implements VariantInventoryItemRepository {
    private final VariantInventoryItemJpaRepository jpaRepository;

    @Override
    public VariantInventoryItem save(VariantInventoryItem link) {
        VariantInventoryItemEntity saved = jpaRepository.saveAndFlush(new VariantInventoryItemEntity(
                UUID.randomUUID(),
                link.variantId().value(),
                link.inventoryItemId().value(),
                link.requiredQuantity()
        ));
        return toDomain(saved);
    }

    @Override
    public List<VariantInventoryItem> findByVariantId(VariantId variantId) {
        return jpaRepository.findByVariantId(variantId.value()).stream().map(this::toDomain).toList();
    }

    @Override
    public List<VariantInventoryItem> findByInventoryItemId(InventoryItemId inventoryItemId) {
        return jpaRepository.findByInventoryItemId(inventoryItemId.value()).stream().map(this::toDomain).toList();
    }

    @Override
    public boolean existsByVariantIdAndInventoryItemId(VariantId variantId, InventoryItemId inventoryItemId) {
        return jpaRepository.existsByVariantIdAndInventoryItemId(variantId.value(), inventoryItemId.value());
    }

    private VariantInventoryItem toDomain(VariantInventoryItemEntity e) {
        return VariantInventoryItem.link(
                new VariantId(e.getVariantId()),
                new InventoryItemId(e.getInventoryItemId()),
                e.getRequiredQuantity()
        );
    }
}

