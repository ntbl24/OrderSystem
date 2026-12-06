package com.abug.catalog.infrastructure.persistence.product;

import com.abug.catalog.application.port.out.ProductStore;
import com.abug.catalog.domain.ProductStatus;
import com.abug.catalog.domain.model.Product;
import com.abug.catalog.domain.valueobject.CategoryId;
import com.abug.catalog.domain.valueobject.Handle;
import com.abug.catalog.domain.valueobject.ProductId;
import java.util.Objects;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@RequiredArgsConstructor
@Transactional
class JpaProductStore implements ProductStore {
    private final ProductRepository repository;

    @Override
    @Transactional(readOnly = true)
    public Optional<Product> findById(ProductId id) {
        return repository.findById(id.value()).map(ProductPersistenceMapper::domain);
    }

    @Override
    public Optional<Product> lockById(ProductId id) {
        return repository.lockById(id.value()).map(ProductPersistenceMapper::domain);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Product> findPublishedByHandle(Handle handle) {
        return repository.findByHandleAndStatus(handle.value(), ProductStatus.PUBLISHED)
                .map(ProductPersistenceMapper::domain);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existsById(ProductId id) {
        return repository.existsById(id.value());
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existsByHandle(Handle handle) {
        return repository.existsByHandle(handle.value());
    }

    @Override
    public Product save(Product product) {
        ProductEntity entity;
        if (product.getId() == null) {
            entity = new ProductEntity();
        } else {
            entity = repository.findById(product.getId().value()).orElseThrow();
            if (!Objects.equals(product.getVersion(), entity.getVersion())) {
                throw new ObjectOptimisticLockingFailureException(ProductEntity.class, product.getId().value());
            }
        }
        ProductPersistenceMapper.update(product, entity);
        return ProductPersistenceMapper.domain(repository.save(entity));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Product> list(ProductStatus status, Pageable pageable) {
        Page<ProductEntity> result = status == null
                ? repository.findAll(pageable)
                : repository.findByStatus(status, pageable);
        return result.map(ProductPersistenceMapper::domain);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Product> searchPublished(String query, CategoryId categoryId, Pageable pageable) {
        return repository.searchPublished(query, categoryId == null ? null : categoryId.value(), pageable)
                .map(ProductPersistenceMapper::domain);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Product> findPublishedByCategory(CategoryId categoryId, Pageable pageable) {
        return repository.findPublishedByCategory(categoryId.value(), pageable)
                .map(ProductPersistenceMapper::domain);
    }
}
