package com.abug.catalog.infrastructure.web.dto;

import com.abug.catalog.domain.model.Product;
import java.time.Instant;
import java.util.UUID;

public record ProductResponse(UUID id, String title, String handle, String subtitle, String description,
                              String brand, String thumbnailUrl, String status, Instant publishedAt,
                              Instant createdAt, Instant updatedAt) {
    public static ProductResponse from(Product product) {
        return new ProductResponse(
                product.getId().value(),
                product.getTitle(),
                product.getHandle().value(),
                product.getSubtitle(),
                product.getDescription(),
                product.getBrand(),
                product.getThumbnailUrl(),
                product.getStatus().name(),
                product.getPublishedAt(),
                product.getCreatedAt(),
                product.getUpdatedAt()
        );
    }
}
