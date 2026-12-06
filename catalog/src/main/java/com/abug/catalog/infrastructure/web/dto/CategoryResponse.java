package com.abug.catalog.infrastructure.web.dto;

import com.abug.catalog.domain.model.Category;
import java.util.List;
import java.util.UUID;

public record CategoryResponse(UUID id, String name, String handle, String description,
                               UUID parentId, boolean active, List<CategoryResponse> children) {
    public static CategoryResponse from(Category category) {
        return new CategoryResponse(
                category.getId().value(),
                category.getName(),
                category.getHandle().value(),
                category.getDescription(),
                category.getParentId() == null ? null : category.getParentId().value(),
                category.isActive(),
                List.of()
        );
    }
}
