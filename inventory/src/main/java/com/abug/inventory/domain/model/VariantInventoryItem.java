package com.abug.inventory.domain.model;

import com.abug.inventory.domain.exception.BusinessRuleViolationException;
import com.abug.inventory.domain.valueobject.InventoryItemId;
import com.abug.inventory.domain.valueobject.VariantId;
import java.util.Objects;

public class VariantInventoryItem {
    private final VariantId variantId;
    private final InventoryItemId inventoryItemId;
    private final int requiredQuantity;

    private VariantInventoryItem(VariantId variantId, InventoryItemId inventoryItemId, int requiredQuantity) {
        this.variantId = Objects.requireNonNull(variantId, "variantId must not be null");
        this.inventoryItemId = Objects.requireNonNull(inventoryItemId, "inventoryItemId must not be null");
        if (requiredQuantity <= 0) {
            throw new BusinessRuleViolationException("requiredQuantity must be positive");
        }
        this.requiredQuantity = requiredQuantity;
    }

    public static VariantInventoryItem link(VariantId variantId, InventoryItemId inventoryItemId, int requiredQuantity) {
        return new VariantInventoryItem(variantId, inventoryItemId, requiredQuantity);
    }

    public VariantId variantId() { return variantId; }
    public InventoryItemId inventoryItemId() { return inventoryItemId; }
    public int requiredQuantity() { return requiredQuantity; }
}

