package com.abug.catalog.infrastructure.web.dto;

import com.abug.catalog.domain.valueobject.OptionValueId;
import com.abug.catalog.domain.model.Variant;
import java.math.BigDecimal;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

public record VariantResponse(UUID id, UUID productId, String sku, String barcode, String title,
                              BigDecimal price, boolean active, Double weight, String dimensions,
                              String material, int position, Set<UUID> optionValueIds) {
    public static VariantResponse from(Variant variant) {
        return new VariantResponse(
                variant.getId().value(),
                variant.getProductId().value(),
                variant.getSku().value(),
                variant.getBarcode(),
                variant.getTitle(),
                variant.getPrice().amount(),
                variant.isActive(),
                variant.getWeight() == null ? null : variant.getWeight().value(),
                variant.getDimensions(),
                variant.getMaterial(),
                variant.getPosition(),
                variant.getOptionValueIds().stream().map(OptionValueId::value).collect(Collectors.toSet())
        );
    }
}
