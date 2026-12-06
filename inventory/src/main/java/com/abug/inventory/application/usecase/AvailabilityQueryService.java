package com.abug.inventory.application.usecase;

import com.abug.inventory.application.port.in.AvailabilityQueryUseCase;
import com.abug.inventory.application.port.out.InventoryItemRepository;
import com.abug.inventory.application.port.out.InventoryLevelRepository;
import com.abug.inventory.application.port.out.StockLocationRepository;
import com.abug.inventory.application.port.out.VariantInventoryItemRepository;
import com.abug.inventory.domain.exception.ResourceNotFoundException;
import com.abug.inventory.domain.model.InventoryItem;
import com.abug.inventory.domain.model.InventoryLevel;
import com.abug.inventory.domain.model.StockLocation;
import com.abug.inventory.domain.model.VariantInventoryItem;
import com.abug.inventory.domain.valueobject.InventoryItemId;
import com.abug.inventory.domain.valueobject.StockLocationId;
import com.abug.inventory.domain.valueobject.VariantId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AvailabilityQueryService implements AvailabilityQueryUseCase {
    private final VariantInventoryItemRepository variantLinkRepository;
    private final InventoryItemRepository itemRepository;
    private final InventoryLevelRepository levelRepository;
    private final StockLocationRepository locationRepository;

    @Override
    public AvailabilitySummary checkVariantAvailability(VariantId variantId, StockLocationId locationId) {
        List<VariantInventoryItem> links = variantLinkRepository.findByVariantId(variantId);
        if (links.isEmpty()) {
            throw new ResourceNotFoundException("No inventory item linked to variant: " + variantId);
        }

        StockLocationId targetLocationId = locationId != null
                ? locationId
                : locationRepository.findDefault().map(StockLocation::id).orElse(null);

        List<ComponentAvailability> components = new ArrayList<>();
        int minSellable = Integer.MAX_VALUE;

        for (VariantInventoryItem link : links) {
            InventoryItem item = itemRepository.findById(link.inventoryItemId())
                    .orElseThrow(() -> new ResourceNotFoundException("Inventory item not found: " + link.inventoryItemId()));
            List<InventoryLevel> levels = targetLocationId != null
                    ? levelRepository.findByItemAndLocation(item.id(), targetLocationId).map(List::of).orElse(List.of())
                    : levelRepository.findByItemId(item.id());

            int stocked = levels.stream().mapToInt(InventoryLevel::stockedQuantity).sum();
            int reserved = levels.stream().mapToInt(InventoryLevel::reservedQuantity).sum();
            int available = levels.stream().mapToInt(InventoryLevel::availableQuantity).sum();
            int sellableForComponent = Math.max(0, available) / link.requiredQuantity();
            minSellable = Math.min(minSellable, sellableForComponent);

            components.add(new ComponentAvailability(
                    item.id(),
                    item.sku(),
                    targetLocationId,
                    stocked,
                    reserved,
                    available,
                    link.requiredQuantity()
            ));
        }

        int finalSellable = minSellable == Integer.MAX_VALUE ? 0 : minSellable;
        return new AvailabilitySummary(variantId, finalSellable > 0, finalSellable, components);
    }

    @Override
    public List<AvailabilitySummary> checkVariantsAvailability(List<VariantId> variantIds, StockLocationId locationId) {
        return variantIds.stream()
                .map(variantId -> checkVariantAvailability(variantId, locationId))
                .toList();
    }

    @Override
    public ItemStockView getItemStock(InventoryItemId itemId) {
        InventoryItem item = itemRepository.findById(itemId)
                .orElseThrow(() -> new ResourceNotFoundException("Inventory item not found: " + itemId));
        return toStockView(item);
    }

    @Override
    public ItemStockView getItemStockBySku(String sku) {
        InventoryItem item = itemRepository.findBySku(sku.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Inventory item not found for SKU: " + sku));
        return toStockView(item);
    }

    private ItemStockView toStockView(InventoryItem item) {
        List<InventoryLevel> levels = levelRepository.findByItemId(item.id());
        Map<StockLocationId, String> locationNames = locationRepository.findAll(false).stream()
                .collect(Collectors.toMap(StockLocation::id, StockLocation::name));

        List<LocationStockView> locationViews = levels.stream()
                .map(level -> new LocationStockView(
                        level.locationId(),
                        locationNames.getOrDefault(level.locationId(), level.locationId().toString()),
                        level.stockedQuantity(),
                        level.reservedQuantity(),
                        level.availableQuantity(),
                        level.incomingQuantity(),
                        level.lowStockThreshold(),
                        level.isLowStock(),
                        level.isOutOfStock()
                ))
                .toList();

        int totalStocked = levels.stream().mapToInt(InventoryLevel::stockedQuantity).sum();
        int totalReserved = levels.stream().mapToInt(InventoryLevel::reservedQuantity).sum();
        int totalAvailable = levels.stream().mapToInt(InventoryLevel::availableQuantity).sum();
        int totalIncoming = levels.stream().mapToInt(InventoryLevel::incomingQuantity).sum();

        return new ItemStockView(
                item.id(),
                item.sku(),
                item.title(),
                totalStocked,
                totalReserved,
                totalAvailable,
                totalIncoming,
                locationViews
        );
    }
}

