package com.abug.catalog.infrastructure.web.dto;

import com.abug.catalog.domain.model.ProductOption;
import java.util.List;
import java.util.UUID;

public record OptionResponse(UUID id, UUID productId, String name, int position,
                             List<OptionValueResponse> values) {
    public static OptionResponse from(ProductOption option) {
        return new OptionResponse(
                option.getId().value(),
                option.getProductId().value(),
                option.getName(),
                option.getPosition(),
                option.getValues().stream().map(OptionValueResponse::from).toList()
        );
    }
}
