package com.abug.catalog.infrastructure.web.dto;

import com.abug.catalog.domain.model.ProductMedia;
import java.util.UUID;

public record MediaResponse(UUID id, UUID productId, UUID variantId, String resourceReference,
                            String url, String mediaType, int position, boolean thumbnail) {
    public static MediaResponse from(ProductMedia media) {
        return new MediaResponse(
                media.getId().value(),
                media.getProductId().value(),
                media.getVariantId() == null ? null : media.getVariantId().value(),
                media.getReference().resourceReference(),
                media.getReference().url(),
                media.getMediaType().name(),
                media.getPosition(),
                media.isThumbnail()
        );
    }
}
