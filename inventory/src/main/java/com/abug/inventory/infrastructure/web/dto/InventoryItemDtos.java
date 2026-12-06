package com.abug.inventory.infrastructure.web.dto;

import com.abug.inventory.domain.model.InventoryItem;
import com.abug.inventory.domain.model.VariantInventoryItem;
import com.abug.inventory.domain.valueobject.UnitOfMeasure;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.UUID;

public final class InventoryItemDtos {
    private InventoryItemDtos() {}

    public record CreateItemRequest(
            @NotBlank(message = "SKU is required") String sku,
            @NotBlank(message = "Title is required") String title,
            boolean requiresShipping,
            UnitOfMeasure unitOfMeasure,
            UUID variantId,
            @Min(value = 1, message = "requiredQuantity must be at least 1") Integer requiredQuantity
    ) {}

    public record LinkVariantRequest(
            @NotNull(message = "variantId is required") UUID variantId,
            @Min(value = 1, message = "requiredQuantity must be at least 1") int requiredQuantity
    ) {}

    public record SyncCatalogRequest(
            @NotBlank(message = "SKU is required") String sku,
            @NotBlank(message = "Title is required") String title
    ) {}

    public record InventoryItemResponse(
            UUID id,
            String sku,
            String title,
            boolean requiresShipping,
            UnitOfMeasure unitOfMeasure,
            Instant createdAt,
            Instant updatedAt
    ) {
        public static InventoryItemResponse from(InventoryItem item) {
            return new InventoryItemResponse(
                    item.id().value(),
                    item.sku(),
                    item.title(),
                    item.requiresShipping(),
                    item.unitOfMeasure(),
                    item.createdAt(),
                    item.updatedAt()
            );
        }
    }

    public record VariantLinkResponse(
            UUID variantId,
            UUID inventoryItemId,
            int requiredQuantity
    ) {
        public static VariantLinkResponse from(VariantInventoryItem link) {
            return new VariantLinkResponse(
                    link.variantId().value(),
                    link.inventoryItemId().value(),
                    link.requiredQuantity()
            );
        }
    }
}

