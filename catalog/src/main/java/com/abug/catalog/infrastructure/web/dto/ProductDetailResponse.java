package com.abug.catalog.infrastructure.web.dto;

import com.abug.catalog.application.port.in.ProductDetail;
import com.abug.catalog.domain.valueobject.CategoryId;
import java.util.List;
import java.util.UUID;

public record ProductDetailResponse(
        ProductResponse product,
        List<UUID> categoryIds,
        List<VariantResponse> variants,
        List<OptionResponse> options,
        List<MediaResponse> media
) {
    public static ProductDetailResponse from(ProductDetail detail) {
        return new ProductDetailResponse(
                ProductResponse.from(detail.product()),
                detail.categoryIds().stream().map(CategoryId::value).toList(),
                detail.variants().stream().map(VariantResponse::from).toList(),
                detail.options().stream().map(OptionResponse::from).toList(),
                detail.media().stream().map(MediaResponse::from).toList()
        );
    }
}
