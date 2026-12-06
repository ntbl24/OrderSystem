package com.abug.catalog.application.command;

import java.math.BigDecimal;
import java.util.Set;
import java.util.UUID;

public record VariantCommand(String sku, String barcode, String title, BigDecimal price, Double weight,
                             String dimensions, String material, Integer position, Set<UUID> optionValueIds) {
    public VariantCommand {
        optionValueIds = optionValueIds == null ? null : Set.copyOf(optionValueIds);
    }
}
