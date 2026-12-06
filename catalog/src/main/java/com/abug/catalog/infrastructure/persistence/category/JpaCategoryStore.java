package com.abug.catalog.infrastructure.persistence.category;

import com.abug.catalog.application.port.out.CategoryStore;
import com.abug.catalog.domain.model.Category;
import com.abug.catalog.domain.valueobject.CategoryId;
import com.abug.catalog.domain.valueobject.Handle;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@RequiredArgsConstructor
@Transactional
class JpaCategoryStore implements CategoryStore {
    private final CategoryRepository repository;

    @Override
    @Transactional(readOnly = true)
    public Optional<Category> findById(CategoryId id) {
        return repository.findById(id.value()).map(CategoryPersistenceMapper::domain);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Category> findByHandle(Handle handle) {
        return repository.findByHandle(handle.value()).map(CategoryPersistenceMapper::domain);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existsById(CategoryId id) {
        return repository.existsById(id.value());
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existsByHandle(Handle handle) {
        return repository.existsByHandle(handle.value());
    }

    @Override
    @Transactional(readOnly = true)
    public List<Category> findByParentId(CategoryId parentId) {
        return repository.findByParentId(parentId.value()).stream()
                .map(CategoryPersistenceMapper::domain).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Category> findAll() {
        return repository.findAllByOrderByNameAsc().stream()
                .map(CategoryPersistenceMapper::domain).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Category> findAllById(Collection<CategoryId> ids) {
        return repository.findAllById(ids.stream().map(CategoryId::value).toList()).stream()
                .map(CategoryPersistenceMapper::domain).toList();
    }

    @Override
    public Category save(Category category) {
        CategoryEntity entity;
        if (category.getId() == null) {
            entity = new CategoryEntity();
        } else {
            entity = repository.findById(category.getId().value()).orElseThrow();
            if (!Objects.equals(category.getVersion(), entity.getVersion())) {
                throw new ObjectOptimisticLockingFailureException(CategoryEntity.class, category.getId().value());
            }
        }
        CategoryPersistenceMapper.update(category, entity);
        return CategoryPersistenceMapper.domain(repository.save(entity));
    }

    @Override
    public void delete(CategoryId id) {
        repository.delete(repository.findById(id.value()).orElseThrow());
    }
}
