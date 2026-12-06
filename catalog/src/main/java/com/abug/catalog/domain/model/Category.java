package com.abug.catalog.domain.model;

import com.abug.catalog.domain.exception.BusinessRuleViolationException;
import com.abug.catalog.domain.valueobject.CategoryId;
import com.abug.catalog.domain.valueobject.Handle;
import java.util.Objects;

public class Category {
    private CategoryId id;
    private Long version;
    private String name;
    private Handle handle;
    private String description;
    private CategoryId parentId;
    private boolean active;

    private Category() {}

    public static Category create(String name, Handle handle, String description, CategoryId parentId) {
        Category category = new Category();
        category.active = true;
        category.update(name, handle, description, parentId);
        return category;
    }

    public static Category reconstitute(CategoryId id, Long version, String name, Handle handle, String description,
                                        CategoryId parentId, boolean active) {
        Category category = new Category();
        category.id = id;
        category.version = version;
        category.name = name;
        category.handle = handle;
        category.description = description;
        category.parentId = parentId;
        category.active = active;
        return category;
    }

    public void update(String name, Handle handle, String description, CategoryId parentId) {
        if (name == null || name.isBlank()) {
            throw new BusinessRuleViolationException("Category name is required");
        }
        if (id != null && id.equals(parentId)) {
            throw new BusinessRuleViolationException("Category cannot be its own parent");
        }
        this.name = name.trim();
        this.handle = Objects.requireNonNull(handle, "Category handle is required");
        this.description = description;
        this.parentId = parentId;
    }

    public void moveTo(CategoryId newParentId) {
        if (id != null && id.equals(newParentId)) {
            throw new BusinessRuleViolationException("Category cannot be its own parent");
        }
        this.parentId = newParentId;
    }

    public void deactivate() { active = false; }
    public void activate() { active = true; }

    public CategoryId getId() { return id; }
    public Long getVersion() { return version; }
    public String getName() { return name; }
    public Handle getHandle() { return handle; }
    public String getDescription() { return description; }
    public CategoryId getParentId() { return parentId; }
    public boolean isActive() { return active; }
}
