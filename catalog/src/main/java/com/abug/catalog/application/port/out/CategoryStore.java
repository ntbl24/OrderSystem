package com.abug.catalog.application.port.out;

import com.abug.catalog.domain.model.Category;
import com.abug.catalog.domain.valueobject.CategoryId;
import com.abug.catalog.domain.valueobject.Handle;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface CategoryStore {
    Optional<Category> findById(CategoryId id);
    Optional<Category> findByHandle(Handle handle);
    boolean existsById(CategoryId id);
    boolean existsByHandle(Handle handle);
    List<Category> findByParentId(CategoryId parentId);
    List<Category> findAll();
    List<Category> findAllById(Collection<CategoryId> ids);
    Category save(Category category);
    void delete(CategoryId id);
}
