package com.abug.inventory.application.usecase;

import com.abug.inventory.application.port.in.InventoryItemUseCase;
import com.abug.inventory.application.port.out.ClockPort;
import com.abug.inventory.application.port.out.InventoryItemRepository;
import com.abug.inventory.application.port.out.VariantInventoryItemRepository;
import com.abug.inventory.domain.exception.ConflictException;
import com.abug.inventory.domain.exception.ResourceNotFoundException;
import com.abug.inventory.domain.model.InventoryItem;
import com.abug.inventory.domain.model.VariantInventoryItem;
import com.abug.inventory.domain.valueobject.InventoryItemId;
import com.abug.inventory.domain.valueobject.VariantId;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class InventoryItemService implements InventoryItemUseCase {
    private final InventoryItemRepository itemRepository;
    private final VariantInventoryItemRepository variantLinkRepository;
    private final ClockPort clock;

    @Override
    @Transactional
    public InventoryItem createItem(CreateItemCommand command) {
        String normalizedSku = command.sku().trim();
        if (itemRepository.existsBySku(normalizedSku)) {
            throw new ConflictException("Inventory item with SKU '" + normalizedSku + "' already exists");
        }
        InventoryItem item = InventoryItem.create(
                normalizedSku,
                command.title(),
                command.requiresShipping(),
                command.unitOfMeasure(),
                clock.now()
        );
        InventoryItem saved = itemRepository.save(item);
        if (command.variantId() != null) {
            int reqQty = command.requiredQuantity() != null ? command.requiredQuantity() : 1;
            variantLinkRepository.save(VariantInventoryItem.link(command.variantId(), saved.id(), reqQty));
        }
        return saved;
    }

    @Override
    @Transactional
    public VariantInventoryItem linkVariant(LinkVariantCommand command) {
        if (itemRepository.findById(command.inventoryItemId()).isEmpty()) {
            throw new ResourceNotFoundException("Inventory item not found: " + command.inventoryItemId());
        }
        if (variantLinkRepository.existsByVariantIdAndInventoryItemId(command.variantId(), command.inventoryItemId())) {
            throw new ConflictException("Variant " + command.variantId() + " is already linked to item " + command.inventoryItemId());
        }
        return variantLinkRepository.save(
                VariantInventoryItem.link(command.variantId(), command.inventoryItemId(), command.requiredQuantity()));
    }

    @Override
    @Transactional
    public InventoryItem syncFromCatalog(SyncFromCatalogCommand command) {
        InventoryItem item = getItem(command.itemId());
        String normalizedSku = command.sku().trim();
        if (!item.sku().equals(normalizedSku) && itemRepository.existsBySku(normalizedSku)) {
            throw new ConflictException("SKU '" + normalizedSku + "' is already used by another inventory item");
        }
        item.syncFromCatalog(normalizedSku, command.title(), clock.now());
        return itemRepository.save(item);
    }

    @Override
    public InventoryItem getItem(InventoryItemId itemId) {
        return itemRepository.findById(itemId)
                .orElseThrow(() -> new ResourceNotFoundException("Inventory item not found: " + itemId));
    }

    @Override
    public InventoryItem getItemBySku(String sku) {
        return itemRepository.findBySku(sku.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Inventory item not found for SKU: " + sku));
    }

    @Override
    public List<InventoryItem> listItems() {
        return itemRepository.findAll();
    }

    @Override
    public List<VariantInventoryItem> getLinksForVariant(VariantId variantId) {
        return variantLinkRepository.findByVariantId(variantId);
    }
}

