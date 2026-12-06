package com.abug.catalog.application.usecase.category;

import com.abug.catalog.application.command.CategoryCommand;
import com.abug.catalog.application.port.in.CategoryUseCase;
import com.abug.catalog.application.port.out.CatalogEventPort;
import com.abug.catalog.application.port.out.CategoryStore;
import com.abug.catalog.application.port.out.ProductCategoryStore;
import com.abug.catalog.application.port.out.ProductStore;
import com.abug.catalog.domain.model.Category;
import com.abug.catalog.domain.exception.BusinessRuleViolationException;
import com.abug.catalog.domain.exception.ConflictException;
import com.abug.catalog.domain.exception.ResourceNotFoundException;
import com.abug.catalog.domain.model.Product;
import com.abug.catalog.domain.valueobject.CategoryId;
import com.abug.catalog.domain.valueobject.Handle;
import com.abug.catalog.domain.valueobject.ProductId;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class CategoryManagementService implements CategoryUseCase {
    private final CategoryStore categories;
    private final ProductCategoryStore productCategories;
    private final ProductStore products;
    private final CatalogEventPort events;

    @Override
    public Category create(CategoryCommand command) {
        CategoryId parentId = command.parentId() == null ? null : CategoryId.of(command.parentId());
        validateParent(parentId, null);
        Handle handle = Handle.of(command.handle());
        if (categories.existsByHandle(handle)) {
            throw new ConflictException("Category handle already exists");
        }
        Category saved = categories.save(Category.create(command.name(), handle, command.description(), parentId));
        events.record("catalog.category.created.v1", saved.getId().value());
        return saved;
    }

    @Override
    public Category update(CategoryId id, CategoryCommand command) {
        Category category = get(id);
        CategoryId parentId = command.parentId() == null ? null : CategoryId.of(command.parentId());
        validateParent(parentId, id);
        Handle handle = Handle.of(command.handle());
        if (!category.getHandle().equals(handle) && categories.existsByHandle(handle)) {
            throw new ConflictException("Category handle already exists");
        }
        category.update(command.name(), handle, command.description(), parentId);
        Category saved = categories.save(category);
        events.record("catalog.category.updated.v1", saved.getId().value());
        return saved;
    }

    @Override
    public Category move(CategoryId id, CategoryId parentId) {
        Category category = get(id);
        validateParent(parentId, id);
        category.moveTo(parentId);
        Category saved = categories.save(category);
        events.record("catalog.category.moved.v1", saved.getId().value());
        return saved;
    }

    @Override
    public void delete(CategoryId id) {
        get(id);
        if (!categories.findByParentId(id).isEmpty()) {
            throw new ConflictException("Delete or move child categories first");
        }
        if (!productCategories.findByCategoryId(id).isEmpty()) {
            throw new ConflictException("Remove products from this category first");
        }
        categories.delete(id);
        events.record("catalog.category.deleted.v1", id.value());
    }

    @Override
    @Transactional(readOnly = true)
    public Category get(CategoryId id) {
        return categories.findById(id).orElseThrow(() -> new ResourceNotFoundException("Category not found"));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Category> tree() {
        return categories.findAll();
    }

    @Override
    public void assign(CategoryId categoryId, ProductId productId) {
        Category category = get(categoryId);
        if (!category.isActive()) {
            throw new BusinessRuleViolationException("Cannot assign product to an inactive category");
        }
        Product product = products.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));
        if (product.isArchived()) {
            throw new BusinessRuleViolationException("Archived product cannot be assigned to a category");
        }
        if (!productCategories.exists(productId, categoryId)) {
            productCategories.add(productId, categoryId);
            events.record("catalog.product.category-assigned.v1", productId.value());
        }
    }

    @Override
    public void remove(CategoryId categoryId, ProductId productId) {
        if (productCategories.exists(productId, categoryId)) {
            productCategories.remove(productId, categoryId);
            events.record("catalog.product.category-removed.v1", productId.value());
        }
    }

    @Override
    public Category setActive(CategoryId id, boolean active) {
        Category category = get(id);
        if (active) category.activate();
        else category.deactivate();
        Category saved = categories.save(category);
        events.record(active ? "catalog.category.activated.v1" : "catalog.category.deactivated.v1", id.value());
        return saved;
    }

    private void validateParent(CategoryId parentId, CategoryId currentId) {
        CategoryId cursor = parentId;
        if (cursor != null && !categories.existsById(cursor)) {
            throw new ResourceNotFoundException("Parent category not found");
        }
        while (cursor != null) {
            if (cursor.equals(currentId)) {
                throw new ConflictException("Category cycle is not allowed");
            }
            cursor = get(cursor).getParentId();
        }
    }
}
