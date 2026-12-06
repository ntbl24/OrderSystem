package com.abug.catalog.application.port.in;

import com.abug.catalog.application.command.CategoryCommand;
import com.abug.catalog.domain.model.Category;
import com.abug.catalog.domain.valueobject.CategoryId;
import com.abug.catalog.domain.valueobject.ProductId;
import java.util.List;

public interface CategoryUseCase {
    Category create(CategoryCommand command);
    Category update(CategoryId id, CategoryCommand command);
    Category move(CategoryId id, CategoryId parentId);
    void delete(CategoryId id);
    Category get(CategoryId id);
    List<Category> tree();
    void assign(CategoryId categoryId, ProductId productId);
    void remove(CategoryId categoryId, ProductId productId);
    Category setActive(CategoryId id, boolean active);
}

