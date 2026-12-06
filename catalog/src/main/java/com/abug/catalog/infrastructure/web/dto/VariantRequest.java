package com.abug.catalog.infrastructure.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.Set;
import java.util.UUID;

public record VariantRequest(
        @NotBlank String sku,
        String barcode,
        String title,
        @NotNull BigDecimal price,
        Double weight,
        String dimensions,
        String material,
        Integer position,
        Set<UUID> optionValueIds
) {}
