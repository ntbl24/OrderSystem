package com.abug.cart.infrastructure.external.httpclient.dto;

import java.math.BigDecimal;
import java.util.Set;
import java.util.UUID;

public record CatalogVariantResponse(
        UUID id,
        UUID productId,
        String sku,
        String barcode,
        String title,
        BigDecimal price,
        boolean active,
        Double weight,
        String dimensions,
        String material,
        int position,
        Set<UUID> optionValueIds
) {}

